package Delinquency_Collections_NPAModule.controller;

import Delinquency_Collections_NPAModule.service.DelinquencyAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/collections/internal/analytics")
@RequiredArgsConstructor
public class AnalyticsInternalController {

    private final DelinquencyAnalyticsService delinquencyAnalyticsService;

    @GetMapping("/overdue-report")
    public Map<String, Object> getOverdueReport() {
        return delinquencyAnalyticsService.getOverdueReport();
    }

    @GetMapping("/loan-ids-by-dpd")
    public List<Long> getLoanAccountIdsByDpdGreaterThan(@RequestParam("dpd") int dpd) {
        return delinquencyAnalyticsService.getLoanAccountIdsByDpdGreaterThan(dpd);
    }
}
