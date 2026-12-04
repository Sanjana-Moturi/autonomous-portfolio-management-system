package com.portfolio.instrument.domain.model;

public enum DayCountConvention {

    ACT_ACT("ACT_ACT"),
    ACT_365("ACT_365"),
    ACT_360("ACT_360"),
    THIRTY_360("30_360");

    private final String databaseValue;

    DayCountConvention(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String getDatabaseValue() {
        return databaseValue;
    }

    public static DayCountConvention fromDatabaseValue(String value) {
        for (DayCountConvention convention : values()) {
            if (convention.databaseValue.equals(value)) {
                return convention;
            }
        }

        throw new IllegalArgumentException(
                "Unsupported day-count convention: " + value);
    }
}