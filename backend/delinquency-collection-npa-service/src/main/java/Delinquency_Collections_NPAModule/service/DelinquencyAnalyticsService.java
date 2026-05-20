package Delinquency_Collections_NPAModule.service;

import Delinquency_Collections_NPAModule.repository.DelinquencyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DelinquencyAnalyticsService {

    private final DelinquencyRepository delinquencyRepository;

    public Map<String, Object> getOverdueReport() {
        List<Object[]> rows = delinquencyRepository.getBucketSummaryWithLoanIds();
        List<Map<String, Object>> buckets = new ArrayList<>();
        long totalOverdueAccounts = 0L;

        for (Object[] row : rows) {
            if (row[0] == null) continue;

            String bucket     = row[0].toString();
            Long accountCount = ((Number) row[1]).longValue();
            String loanIds    = row[2] != null ? row[2].toString() : "";

            Map<String, Object> bucketMap = new HashMap<>();
            bucketMap.put("bucket", bucket);
            bucketMap.put("accountCount", accountCount);
            bucketMap.put("loanAccountIds", loanIds);
            buckets.add(bucketMap);

            totalOverdueAccounts += accountCount;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("buckets", buckets);
        result.put("totalOverdueAccounts", totalOverdueAccounts);
        return result;
    }

    // Returns the distinct loanAccountIds currently at DPD greater than the
    // supplied threshold. Used by loan-account-and-disburse-service to compute
    // PAR (Portfolio at Risk) without cross-schema joins.
    public List<Long> getLoanAccountIdsByDpdGreaterThan(int dpd) {
        return delinquencyRepository.findLoanAccountIdsByDpdGreaterThan(dpd);
    }
}
