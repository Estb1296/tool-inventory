package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.ToolCheckInRequest;
import com.restaurant.saas_backend.dto.ToolCheckOutRequest;
import com.restaurant.saas_backend.dto.ToolScanResponse;
import com.restaurant.saas_backend.exception.ConflictException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.*;
import com.restaurant.saas_backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

import java.util.UUID;

@Service
public class ToolScanService {

    private final ToolRepository toolRepository;
    private final StorageLocationRepository locationRepository;
    private final JobRepository jobRepository;
    private final ToolTransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public ToolScanService(
            ToolRepository toolRepository,
            StorageLocationRepository locationRepository,
            JobRepository jobRepository,
            ToolTransactionRepository transactionRepository,
            UserRepository userRepository
    ) {
        this.toolRepository = toolRepository;
        this.locationRepository = locationRepository;
        this.jobRepository = jobRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ToolScanResponse checkOut(String actorEmployeeNumber, ToolCheckOutRequest req) {
        UUID eventId = req.eventId() != null ? req.eventId() : UUID.randomUUID();

        // Retry of a request we already processed: return current state, write nothing.
        Optional<ToolTransaction> prior = transactionRepository.findByEventId(eventId);
        if (prior.isPresent()) {
            return replay(eventId, prior.get(), ToolTransaction.Action.CHECK_OUT);
        }

        User actor = requireUser(actorEmployeeNumber);

        Tool tool = toolRepository.findByQrTokenForUpdate(req.toolQrToken())
                .orElseThrow(() -> new ResourceNotFoundException("Unknown tool QR token"));

        if (tool.getStatus() != Tool.Status.AVAILABLE) {
            throw new ConflictException("Tool is not available for check-out: " + tool.getStatus());
        }

        Job job = null;
        if (req.jobNumber() != null && !req.jobNumber().isBlank()) {
            job = jobRepository.findByJobNumber(req.jobNumber().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Unknown job: " + req.jobNumber()));
            if (job.getStatus() != Job.Status.OPEN) {
                throw new ConflictException("Job is closed: " + job.getJobNumber());
            }
        }

        tool.setStatus(Tool.Status.CHECKED_OUT);
        tool.setCurrentHolder(actor);
        tool.setCurrentJob(job);
        tool.setDueAt(req.dueAt());

        ToolTransaction tx = ToolTransaction.builder()
                .eventId(eventId)
                .tool(tool)
                .actorUser(actor)
                .holderUser(actor)
                .job(job)
                .expectedLocation(tool.getHomeLocation())
                .action(ToolTransaction.Action.CHECK_OUT)
                .wrongShelf(false)
                .notes(req.notes())
                .build();
        transactionRepository.save(tx);

        return toResponse(eventId, tool, tool.getCurrentLocation(), false);
    }

    // noRollbackFor: the wrong-shelf audit row must be saved even though we then throw.
// Nothing else has been changed by that point, so keeping the transaction is safe.
    @Transactional(noRollbackFor = ConflictException.class)
    public ToolScanResponse checkIn(String actorEmployeeNumber, ToolCheckInRequest req) {
        UUID eventId = req.eventId() != null ? req.eventId() : UUID.randomUUID();

        Optional<ToolTransaction> prior = transactionRepository.findByEventId(eventId);
        if (prior.isPresent()) {
            return replay(eventId, prior.get(), ToolTransaction.Action.CHECK_IN);
        }

        User actor = requireUser(actorEmployeeNumber);

        Tool tool = toolRepository.findByQrTokenForUpdate(req.toolQrToken())
                .orElseThrow(() -> new ResourceNotFoundException("Unknown tool QR token"));

        if (tool.getStatus() != Tool.Status.CHECKED_OUT) {
            throw new ConflictException("Tool is not checked out: " + tool.getStatus());
        }

        StorageLocation scannedLoc = locationRepository.findByQrToken(req.locationQrToken())
                .orElseThrow(() -> new ResourceNotFoundException("Unknown location QR token"));
        if (!scannedLoc.isActive()) {
            throw new ConflictException("Location is inactive: " + scannedLoc.getCode());
        }

        StorageLocation expectedLoc = tool.getHomeLocation();
        boolean wrongShelf = !scannedLoc.getId().equals(expectedLoc.getId());

        if (wrongShelf && !req.allowWrongShelf()) {
            recordWrongShelfAttempt(tool, actor, scannedLoc, expectedLoc, req.notes());
            throw new ConflictException(
                    "Wrong shelf: expected " + expectedLoc.getCode() + ", scanned " + scannedLoc.getCode());
        }

        User previousHolder = tool.getCurrentHolder();
        Job previousJob = tool.getCurrentJob();

        tool.setStatus(Tool.Status.AVAILABLE);
        tool.setCurrentHolder(null);
        tool.setCurrentJob(null);
        tool.setDueAt(null);
        tool.setCurrentLocation(scannedLoc);

        ToolTransaction tx = ToolTransaction.builder()
                .eventId(eventId)
                .tool(tool)
                .actorUser(actor)
                .holderUser(previousHolder)
                .job(previousJob)
                .scannedLocation(scannedLoc)
                .expectedLocation(expectedLoc)
                .action(ToolTransaction.Action.CHECK_IN)
                .wrongShelf(wrongShelf)
                .notes(req.notes())
                .build();
        transactionRepository.save(tx);

        return toResponse(eventId, tool, scannedLoc, wrongShelf);
    }

    // Plain private method now: it runs inside checkIn's transaction.
    private void recordWrongShelfAttempt(Tool tool, User actor, StorageLocation scannedLoc,
                                         StorageLocation expectedLoc, String notes) {
        ToolTransaction attempt = ToolTransaction.builder()
                .tool(tool)
                .actorUser(actor)
                .holderUser(tool.getCurrentHolder())
                .job(tool.getCurrentJob())
                .scannedLocation(scannedLoc)
                .expectedLocation(expectedLoc)
                .action(ToolTransaction.Action.WRONG_SHELF_ATTEMPT)
                .wrongShelf(true)
                .notes(notes)
                .build();
        transactionRepository.save(attempt);
    }

    /** A retried request: report the tool's current state and write nothing new. */
    private ToolScanResponse replay(UUID eventId, ToolTransaction prior, ToolTransaction.Action expected) {
        if (prior.getAction() != expected) {
            throw new ConflictException("eventId was already used for a different action");
        }
        Tool tool = prior.getTool();
        return toResponse(eventId, tool, tool.getCurrentLocation(), prior.isWrongShelf());
    }

    private User requireUser(String employeeNumber) {
        return userRepository.findByEmployeeNumber(employeeNumber)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private ToolScanResponse toResponse(
            UUID eventId,
            Tool tool,
            StorageLocation scannedLoc,
            boolean wrongShelf
    ) {
        String holderEmp = tool.getCurrentHolder() != null
                ? tool.getCurrentHolder().getEmployeeNumber()
                : null;
        return new ToolScanResponse(
                eventId,
                tool.getAssetTag(),
                tool.getName(),
                tool.getStatus(),
                holderEmp,
                tool.getHomeLocation().getCode(),
                scannedLoc != null ? scannedLoc.getCode() : null,
                wrongShelf,
                tool.getDueAt()
        );
    }
}