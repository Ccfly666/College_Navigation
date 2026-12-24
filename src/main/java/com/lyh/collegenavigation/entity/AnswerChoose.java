package com.lyh.collegenavigation.entity;


import java.util.ArrayList;

public class AnswerChoose {
    private ArrayList<ArrayList<Integer>> answer_choose;

    public AnswerChoose() {
    }

    public AnswerChoose(ArrayList<ArrayList<Integer>> answer_choose) {
        this.answer_choose = answer_choose;
    }

    /**
     * 获取
     * @return answer_choose
     */
    public ArrayList<ArrayList<Integer>> getAnswer_choose() {
        return answer_choose;
    }

    /**
     * 设置
     * @param answer_choose
     */
    public void setAnswer_choose(ArrayList<ArrayList<Integer>> answer_choose) {
        this.answer_choose = answer_choose;
    }

    public String toString() {
        return "AnswerChoose{answer_choose = " + answer_choose + "}";
    }
}
