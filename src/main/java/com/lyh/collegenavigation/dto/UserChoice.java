package com.lyh.collegenavigation.dto;

public class UserChoice {
    private int[] answer_choose;

    public int[] getAnswer_choose() {
        return answer_choose;
    }

    public void setAnswer_choose(int[] answer_choose) {
        this.answer_choose = answer_choose;
    }

    @Override
    public String toString() {
        return "UserChoice{answer_choose = " + answer_choose + "}";
    }
}
