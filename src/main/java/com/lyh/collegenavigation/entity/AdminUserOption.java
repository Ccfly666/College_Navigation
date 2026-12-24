package com.lyh.collegenavigation.entity;
import com.lyh.collegenavigation.dto.PageRequest;

public class AdminUserOption extends PageRequest {
    private String identify;
    private String status;
    private String findusername;
    private  String sort;


    public AdminUserOption() {
    }

    public AdminUserOption(String identify, String status, String findusername, String sort) {
        this.identify = identify;
        this.status = status;
        this.findusername = findusername;
        this.sort = sort;
    }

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
     * @return findusername
     */
    public String getFindusername() {
        return findusername;
    }

    /**
     * 设置
     * @param findusername
     */
    public void setFindusername(String findusername) {
        this.findusername = findusername;
    }

    /**
     * 获取
     * @return sort
     */
    public String getSort() {
        return sort;
    }

    /**
     * 设置
     * @param sort
     */
    public void setSort(String sort) {
        this.sort = sort;
    }

    public String toString() {
        return "AdminUserOption{identify = " + identify + ", status = " + status + ", findusername = " + findusername + ", sort = " + sort + "}";
    }
}
