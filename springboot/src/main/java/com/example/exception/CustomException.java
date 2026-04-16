package com.example.exception;

public class CustomException extends RuntimeException { // 自定义异常类，继承自RuntimeException

    private String msg; // 异常信息

    public CustomException(String msg) {
        // 构造方法，接收异常信息作为参数
        super(msg); // 调用父类构造函数设置异常消息
        this.msg = msg; // 初始化异常信息
    }

    public String getMsg() {
        // 获取异常信息的方法
        return msg;
    }

    public void setMsg(String msg) {
        // 设置异常信息的方法
        this.msg = msg;
    }
}

