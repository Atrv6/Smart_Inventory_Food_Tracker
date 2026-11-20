package com.smartpantry.household;

public enum HouseholdRole {
    OWNER, ADMIN, MEMBER;

    public boolean isAdmin() {
        return this == OWNER || this == ADMIN;
    }
}
