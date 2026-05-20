package Delinquency_Collections_NPAModule.dto;

import Delinquency_Collections_NPAModule.enums.ActionType;
import lombok.Data;

@Data
public class CollectionActionRequest {
    private Long loanAccountId;
    private ActionType actionType;
    private String notes;
}
