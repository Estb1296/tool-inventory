package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.LocationRequest;
import com.restaurant.saas_backend.dto.LocationResponse;
import com.restaurant.saas_backend.dto.ToolRequest;
import com.restaurant.saas_backend.dto.ToolResponse;
import com.restaurant.saas_backend.exception.ConflictException;
import com.restaurant.saas_backend.exception.DuplicateResourceException;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.StorageLocation;
import com.restaurant.saas_backend.model.Tool;
import com.restaurant.saas_backend.repository.StorageLocationRepository;
import com.restaurant.saas_backend.repository.ToolRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class CatalogService {

    private static final Pattern CODE = Pattern.compile("^[A-Z0-9-]{1,64}$");

    private final ToolRepository toolRepository;
    private final StorageLocationRepository locationRepository;

    public CatalogService(ToolRepository toolRepository, StorageLocationRepository locationRepository) {
        this.toolRepository = toolRepository;
        this.locationRepository = locationRepository;
    }

    // ---------- Locations ----------

    /** All shelves, sorted by code. */
    @Transactional(readOnly = true)
    public List<LocationResponse> listLocations() {
        return locationRepository.findAll(Sort.by("code")).stream().map(LocationResponse::from).toList();
    }

    /** Single shelf by ID. */
    @Transactional(readOnly = true)
    public LocationResponse getLocation(Long id) {
        return LocationResponse.from(requireLocation(id));
    }

    /** Creates a shelf; the code is upper-cased and must be unique. The QR token is generated automatically. */
    @Transactional
    public LocationResponse createLocation(LocationRequest r) {
        String code = normalizeCode(r.code(), "code");
        if (locationRepository.existsByCode(code)) {
            throw new DuplicateResourceException("Location code already exists: " + code);
        }
        StorageLocation loc = StorageLocation.builder()
                .code(code).zone(clean(r.zone())).description(clean(r.description())).build();
        return LocationResponse.from(locationRepository.save(loc));
    }

    /** Updates a shelf's code, zone and description. The QR token never changes. */
    @Transactional
    public LocationResponse updateLocation(Long id, LocationRequest r) {
        StorageLocation loc = requireLocation(id);
        String code = normalizeCode(r.code(), "code");
        if (!code.equals(loc.getCode()) && locationRepository.existsByCode(code)) {
            throw new DuplicateResourceException("Location code already exists: " + code);
        }
        loc.setCode(code);
        loc.setZone(clean(r.zone()));
        loc.setDescription(clean(r.description()));
        return LocationResponse.from(loc);
    }

    /** Activates or deactivates a shelf. A shelf with live tools homed on it cannot be deactivated. */
    @Transactional
    public LocationResponse setLocationActive(Long id, boolean active) {
        StorageLocation loc = requireLocation(id);
        if (!active && toolRepository.existsByHomeLocationIdAndStatusNot(id, Tool.Status.RETIRED)) {
            throw new ConflictException("Move or retire the tools whose home is this shelf first");
        }
        loc.setActive(active);
        return LocationResponse.from(loc);
    }

    // ---------- Tools ----------

    /** All tools, or only those with the given status. */
    @Transactional(readOnly = true)
    public List<ToolResponse> listTools(Tool.Status status) {
        List<Tool> tools = status == null
                ? toolRepository.findAllWithDetails()
                : toolRepository.findByStatusWithDetails(status);
        return tools.stream().map(ToolResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ToolResponse getTool(Long id) {
        return ToolResponse.from(toolRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tool not found: " + id)));
    }

    /** Creates a tool on an active shelf. It starts AVAILABLE, and the QR token is generated automatically. */
    @Transactional
    public ToolResponse createTool(ToolRequest r) {
        String tag = normalizeCode(r.assetTag(), "assetTag");
        if (toolRepository.existsByAssetTag(tag)) {
            throw new DuplicateResourceException("Asset tag already exists: " + tag);
        }
        StorageLocation home = requireLocation(r.homeLocationId());
        if (!home.isActive()) {
            throw new ConflictException("Location is inactive: " + home.getCode());
        }
        Tool tool = Tool.builder()
                .assetTag(tag).name(r.name().trim()).category(clean(r.category()))
                .serialNumber(clean(r.serialNumber())).epicorPartNum(clean(r.epicorPartNum()))
                .homeLocation(home).build();
        return ToolResponse.from(toolRepository.save(tool));
    }

    /** Edits a tool's details and home shelf. Status is changed separately. */
    @Transactional
    public ToolResponse updateTool(Long id, ToolRequest r) {
        Tool tool = toolRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tool not found: " + id));
        String tag = normalizeCode(r.assetTag(), "assetTag");
        if (!tag.equals(tool.getAssetTag()) && toolRepository.existsByAssetTag(tag)) {
            throw new DuplicateResourceException("Asset tag already exists: " + tag);
        }
        StorageLocation home = requireLocation(r.homeLocationId());
        if (!home.getId().equals(tool.getHomeLocation().getId()) && !home.isActive()) {
            throw new ConflictException("Location is inactive: " + home.getCode());
        }
        tool.setAssetTag(tag);
        tool.setName(r.name().trim());
        tool.setCategory(clean(r.category()));
        tool.setSerialNumber(clean(r.serialNumber()));
        tool.setEpicorPartNum(clean(r.epicorPartNum()));
        tool.setHomeLocation(home);
        return ToolResponse.from(tool);
    }

    /**
     * Moves a tool between AVAILABLE, MAINTENANCE and RETIRED. CHECKED_OUT is only set by a real
     * check-out, and a tool that is out must be checked in first.
     */
    @Transactional
    public ToolResponse changeStatus(Long id, Tool.Status target) {
        if (target == Tool.Status.CHECKED_OUT) {
            throw new InvalidInputException("A tool becomes CHECKED_OUT only through a check-out scan");
        }
        Tool tool = toolRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tool not found: " + id));
        if (tool.getStatus() == Tool.Status.CHECKED_OUT) {
            throw new ConflictException("Check the tool in before changing its status");
        }
        tool.setStatus(target);
        return ToolResponse.from(tool);
    }

    // ---------- helpers ----------

    private StorageLocation requireLocation(Long id) {
        return locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found: " + id));
    }

    private String normalizeCode(String raw, String label) {
        String v = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(v).matches()) {
            throw new InvalidInputException(label + " may contain only letters, numbers and dashes (max 64)");
        }
        return v;
    }

    private String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }


}
