# **LoanCore360 – Core Banking Loan Origination, Disbursement & Servicing System**

## **1. Introduction**

LoanCore360 is a web-based **Core Banking Loan Management System** that manages the full lifecycle of loans — **origination, appraisal, approval, account creation, disbursement, interest accrual, repayments, collections, and closure**.

It runs as part of a bank’s Core Banking Suite with:

*   **REST API backend** (Spring Boot)
*   **React frontend**
*   Real-time loan processing & configurable rules

### **Actors / Users**

*   **Customer** – applies for loans, views EMI schedule
*   **Branch Officer** – captures applications & documents
*   **Credit Approver** – approves/declines
*   **Operations Officer** – account creation, disbursement
*   **Collections Officer** – overdue & recovery handling
*   **Bank Admin** – product & rule configuration

***

## **Module Overview**

### **Module 1: Identity & Access Management**

Handles **Authentication**, **Role-Based Access Control (RBAC)**, and **Audit Logging**.

***

## **Identity & Access Management – Key Features**

### **Features**

*   User Login
*   Role-Based Access
*   Audit Logs

### **Entities**

#### **User**

*   UserID
*   Name
*   Role (Customer / BranchOfficer / Approver / Operations / Collections / Admin)
*   Email
*   Phone

#### **AuditLog**

*   AuditID
*   UserID
*   Action
*   Resource
*   Timestamp
*   Metadata

***

# **Git Setup Commands in Git bash(Company Laptop Friendly)**

## **1. Check Existing Git Credentials**

```bash
git config --global --list
```

## **2. Set Git Credentials** 

```bash
git config --global user.name "Your Name"
git config --global user.email "your.email@company.com"
```

## **3. Verify After Setting**

```bash
git config --global --list
```

Do this, as you don't want to mix in between personal email and company email work!


# ✅ **4. Clone the Repository & Authenticate using Credential helper**

```bash
git clone https://github.com/J-Jaganathan/LoanCore360.git
```
You will be directed to sign in, after it's done, it's set. We will soon start working on Project.

