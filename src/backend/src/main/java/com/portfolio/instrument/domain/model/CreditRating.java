package com.portfolio.instrument.domain.model;

import java.util.Arrays;

public enum CreditRating {

    AAA("AAA"),
    AA_PLUS("AA+"),
    AA("AA"),
    AA_MINUS("AA-"),
    A_PLUS("A+"),
    A("A"),
    A_MINUS("A-"),
    BBB_PLUS("BBB+"),
    BBB("BBB"),
    BBB_MINUS("BBB-"),
    BB_PLUS("BB+"),
    BB("BB"),
    BB_MINUS("BB-"),
    B_PLUS("B+"),
    B("B"),
    B_MINUS("B-"),
    C("C"),
    D("D"),
    NOT_RATED("NR");

    private final String code;

    CreditRating(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static CreditRating fromCode(String code) {
        return Arrays.stream(values())
                .filter(rating -> rating.code.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unsupported credit rating: " + code));
    }
}