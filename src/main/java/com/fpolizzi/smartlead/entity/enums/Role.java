package com.fpolizzi.smartlead.entity.enums;

/**
 * One role per account. DEMO is the demo account for people trying the app: it can do what ADMIN can,
 * but only ever against the demo database, which holds fake records.
 */
public enum Role {
    ADMIN,
    USER,
    DEMO
}
