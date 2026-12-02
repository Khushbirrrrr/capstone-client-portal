package com.capstone.clientportal.controller;

import com.capstone.clientportal.service.AllocationReleaseService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
public class AllocationReleaseController {
    private final AllocationReleaseService service;
    public AllocationReleaseController(AllocationReleaseService service) { this.service = service; }

    @GetMapping("/api/matching/release/{termId}")
    public AllocationReleaseService.Summary summary(@PathVariable Long termId) {
        return service.summary(termId);
    }

    @PostMapping("/api/matching/release/{termId}")
    public AllocationReleaseService.Summary publish(@PathVariable Long termId, Principal principal) {
        return service.publish(termId, principal.getName());
    }

    @GetMapping("/api/matching/release/{termId}/csv")
    public ResponseEntity<String> export(@PathVariable Long termId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=allocations-" + termId + ".csv")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(service.csv(termId));
    }

    @GetMapping("/api/student/allocation")
    public ResponseEntity<AllocationReleaseService.StudentAllocation> student(Principal principal) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.studentAllocation(principal.getName()));
    }
}
