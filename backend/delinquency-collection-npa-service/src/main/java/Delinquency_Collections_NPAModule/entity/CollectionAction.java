package Delinquency_Collections_NPAModule.entity;

import Delinquency_Collections_NPAModule.enums.ActionType;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "collection_actions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CollectionAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long actionId;

    @Column(nullable = false)
    private Long loanAccountId;

    @Enumerated(EnumType.STRING)
    private ActionType actionType; // Call, Visit, Email, Notice

    @Column(length = 1000)
    private String notes;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actionDate;

    // ID of the Collections officer who recorded this action. Used to scope
    // the Action Log so officer A doesn't see officer B's notes. Nullable
    // so historical rows created before this column was added still load.
    // ADMIN sees every row regardless.
    private Long createdByUserId;

    // Cached username of the officer at the time of the action so the
    // dashboard can show "Posted by Alice" without a Feign hop to
    // identity-service. Not authoritative - if the user is renamed later,
    // the source of truth lives in identity-service.
    private String createdByUsername;
}
