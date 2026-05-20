package com.loancore360.product_service.enums;

/**
 * Defines the category of charges applicable to a loan product or account.
 * Maps to MySQL ENUM('Processing', 'Prepayment', 'Penal') in the database.
 */
public enum ChargeType {

    Processing,

    Prepayment,

    Penal;
}