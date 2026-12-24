package com.lyh.collegenavigation.entity;

public class User {
    private String username;
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    @com.alibaba.fastjson.annotation.JSONField(serialize = false)
    private String password;
    private java.math.BigDecimal money;
    private String identify;
    private String sex;
    private String phone;
    private String email;
    private String status;
    private String src;
    private String time;


    public User() {
    }


    /**
     * 获取
     * @return username
     */
    public String getUsername() {
        return username;
    }

    /**
     * 设置
     * @param username
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /**
     * 获取
     * @return password
     */
    public String getPassword() {
        return password;
    }

    /**
     * 设置
     * @param password
     */
    public void setPassword(String password) {
        this.password = password;
    }

    /**
     * 获取
     * @return v
     */


    /**
     * 设置
     * @param v
     */


    /**
     * 获取
     * @return money
     */
    public java.math.BigDecimal getMoney() {
        return money;
    }

    /**
     * 设置
     * @param money
     */
    public void setMoney(java.math.BigDecimal money) {
        this.money = money;
    }

    /**
     * 获取
     * 历史字段已停用
     */


    /**
     * 设置
     * 历史字段已停用
     */


    /**
     * 获取
     * @return identify
     */
    public String getIdentify() {
        return identify;
    }

    /**
     * 设置
     * @param identify
     */
    public void setIdentify(String identify) {
        this.identify = identify;
    }

    /**
     * 获取
     * @return sex
     */
    public String getSex() {
        return sex;
    }

    /**
     * 设置
     * @param sex
     */
    public void setSex(String sex) {
        this.sex = sex;
    }

    /**
     * 获取
     * @return phone
     */
    public String getPhone() {
        return phone;
    }

    /**
     * 设置
     * @param phone
     */
    public void setPhone(String phone) {
        this.phone = phone;
    }

    /**
     * 获取
     * @return email
     */
    public String getEmail() {
        return email;
    }

    /**
     * 设置
     * @param email
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * 获取
     * @return status
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置
     * @param status
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * 获取
     * @return src
     */
    public String getSrc() {
        return src;
    }

    /**
     * 设置
     * @param src
     */
    public void setSrc(String src) {
        this.src = src;
    }

    /**
     * 获取
     * @return time
     */
    public String getTime() {
        return time;
    }

    /**
     * 设置
     * @param time
     */
    public void setTime(String time) {
        this.time = time;
    }

    public String toString() {
        return "User{username = " + username + ", password = [redacted]" + ", money = " + money + ", identify = " + identify + ", sex = " + sex + ", phone = " + phone + ", email = " + email + ", status = " + status + ", src = " + src + ", time = " + time + "}";
    }
}
