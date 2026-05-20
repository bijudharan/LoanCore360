package Delinquency_Collections_NPAModule.entity;

import Delinquency_Collections_NPAModule.enums.Status;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "delinquency_records")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class DelinquencyRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long delinquencyId;

    @Column(nullable = false)
    private Long loanAccountId;

    private Integer daysPastDue;

    private String bucket; // 0-30, 31-60, 61-90, 90+

    @Enumerated(EnumType.STRING)
    private Status status; // Active, Resolved, NPA
}
