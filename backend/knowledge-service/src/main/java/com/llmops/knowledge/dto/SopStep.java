package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.List;

@Data
public class SopStep {

    private int seq;
    private String action;
    private String detail;
    private String expectedResult;
    private String verificationMethod;
    private List<String> toolRequired;
    private int estimatedMinutes = 5;
    private boolean mandatory = true;
    private double weight;
    private boolean done = false;
    private String source;
    private String doneAt;
}
