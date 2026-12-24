package com.lyh.collegenavigation.entity;


import java.util.ArrayList;

public class QuestionData {
    private int sum;
    private ArrayList<String> content= new ArrayList<>();;

    private ArrayList<String[]> answer= new ArrayList<>();;

    public QuestionData() {
    }

    public QuestionData(int sum, ArrayList<String> content, ArrayList<String[]> answer) {
        this.sum = sum;
        this.content = content;
        this.answer = answer;
    }

    /**
     * 获取
     * @return sum
     */
    public int getSum() {
        return sum;
    }

    /**
     * 设置
     * @param sum
     */
    public void setSum(int sum) {
        this.sum = sum;
    }

    /**
     * 获取
     * @return content
     */
    public ArrayList<String> getContent() {
        return content;
    }

    /**
     * 设置
     * @param content
     */
    public void setContent(ArrayList<String> content) {
        this.content = content;
    }

    /**
     * 获取
     * @return answer
     */
    public ArrayList<String[]> getAnswer() {
        return answer;
    }

    /**
     * 设置
     * @param answer
     */
    public void setAnswer(ArrayList<String[]> answer) {
        this.answer = answer;
    }

    public String toString() {
        return "QuestionData{sum = " + sum + ", content = " + content + ", answer = " + answer + "}";
    }
}
