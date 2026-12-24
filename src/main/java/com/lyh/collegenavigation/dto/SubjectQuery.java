package com.lyh.collegenavigation.dto;

public class SubjectQuery extends PageRequest {
    private String name;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
