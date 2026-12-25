package com.restaurant.saas_backend.config;

import com.restaurant.saas_backend.model.Job;
import com.restaurant.saas_backend.model.StorageLocation;
import com.restaurant.saas_backend.model.Tool;
import com.restaurant.saas_backend.repository.JobRepository;
import com.restaurant.saas_backend.repository.StorageLocationRepository;
import com.restaurant.saas_backend.repository.ToolRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Loads sample shelves, tools and jobs for local development and the demo.
 * Runs only with the "dev" profile and only when the tools table is empty.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private final ToolRepository toolRepository;
    private final StorageLocationRepository locationRepository;
    private final JobRepository jobRepository;

    public DevDataSeeder(ToolRepository toolRepository,
                         StorageLocationRepository locationRepository,
                         JobRepository jobRepository) {
        this.toolRepository = toolRepository;
        this.locationRepository = locationRepository;
        this.jobRepository = jobRepository;
    }

    @Override
    public void run(String... args) {
        if (toolRepository.count() > 0) {
            return;
        }

        // 10 shelves: A-01, A-02, B-01, ... E-02
        List<StorageLocation> shelves = new ArrayList<>();
        for (String zone : new String[]{"A", "B", "C", "D", "E"}) {
            for (int i = 1; i <= 2; i++) {
                shelves.add(StorageLocation.builder()
                        .code(zone + "-0" + i)
                        .zone(zone)
                        .description("Zone " + zone + ", shelf " + i)
                        .build());
            }
        }
        shelves = locationRepository.saveAll(shelves);

        // 50 tools spread across the shelves
        String[][] types = {
                {"Torque Wrench", "Hand tool"}, {"Cordless Drill", "Power tool"},
                {"Digital Caliper", "Measuring"}, {"Multimeter", "Electrical"},
                {"Crimping Tool", "Electrical"}, {"Socket Set", "Hand tool"},
                {"Heat Gun", "Power tool"}, {"Wire Stripper", "Electrical"},
                {"Level", "Measuring"}, {"Rivet Gun", "Power tool"}
        };
        List<Tool> tools = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            String[] type = types[i % types.length];
            tools.add(Tool.builder()
                    .assetTag(String.format("T-%04d", i + 1))
                    .name(type[0] + " #" + (i / types.length + 1))
                    .category(type[1])
                    .serialNumber("SN-" + (100000 + i))
                    .homeLocation(shelves.get(i % shelves.size()))
                    .build());
        }
        toolRepository.saveAll(tools);

        // 10 open jobs
        List<Job> jobs = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            jobs.add(Job.builder()
                    .jobNumber("J-" + (1000 + i))
                    .description("Sample assembly job " + i)
                    .build());
        }
        jobRepository.saveAll(jobs);
    }
}