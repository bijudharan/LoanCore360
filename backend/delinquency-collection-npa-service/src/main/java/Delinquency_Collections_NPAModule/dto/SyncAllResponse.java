package Delinquency_Collections_NPAModule.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Summary returned by the end-of-day collections sweep.
 *
 *   loansScanned         - total loans we attempted to evaluate
 *   loansSkipped         - loans we skipped (CLOSED, missing schedule, etc.)
 *   delinquenciesUpdated - DelinquencyRecord rows created/updated as a
 *                          result of this sweep
 *   newNpa               - loans whose status flipped to NPA during this run
 *                          (does not include sibling-contagion flips, those
 *                          are logged separately server-side)
 *   autoResolved         - loans whose delinquency was auto-cleared because
 *                          every installment is now PAID
 *   failures             - per-loan failures swallowed so the batch could
 *                          finish; non-zero means check the service log
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SyncAllResponse {
    private int loansScanned;
    private int loansSkipped;
    private int delinquenciesUpdated;
    private int newNpa;
    private int autoResolved;
    private int failures;
}
