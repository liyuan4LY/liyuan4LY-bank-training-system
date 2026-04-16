package com.example.dto;

import java.util.List;

/**
 * 批量删除请求体
 * 支持单条/批量删除：单条传 ids=[id]，批量传 ids=[id1,id2,...]
 */
public class BatchDeleteRequest {

    private List<Integer> ids;

    public List<Integer> getIds() {
        return ids;
    }

    public void setIds(List<Integer> ids) {
        this.ids = ids;
    }
}
