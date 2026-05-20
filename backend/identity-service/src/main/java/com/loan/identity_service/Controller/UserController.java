package com.loan.identity_service.Controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/users")
public class UserController {

    @GetMapping("/admin/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public String adminAccess(){
        return "Admin Access Granted";
    }

    @GetMapping("/branchofficer/dashboard")
    @PreAuthorize("hasRole('BRANCH_OFFICER')")
    public String managerAccess(){
        return "Branch Officer Access Granted";
    }

    @GetMapping("/approver/dashboard")
    @PreAuthorize("hasRole('APPROVER')")
    public String approverAccess(){
        return "Approver Access Granted";
    }


    @GetMapping("/operations/dashboard")
    @PreAuthorize("hasRole('OPERATIONS')")
    public String operationsAccess(){
        return "Operations Officer Access Granted";
    }


    @GetMapping("/collections/dashboard")
    @PreAuthorize("hasRole('COLLECTIONS')")
    public String collectionsAccess(){
        return "Collections Officer Access Granted";
    }


    @GetMapping("/customer/dashboard")
    @PreAuthorize("hasRole('CUSTOMER')")
    public String customerAccess(){
        return "Customer Access Granted";
    }

}
