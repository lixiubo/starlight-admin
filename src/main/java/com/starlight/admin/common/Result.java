package com.starlight.admin.common;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class Result<T> implements Serializable {

    private int code;
    private String message;
    private T data;
    private long total; // 分页总数

    public static <T> Result<T> success(T data) {
        Result<T> r = new Result<>();
        r.setCode(200);
        r.setMessage("success");
        r.setData(data);
        return r;
    }

    public static <T> Result<T> success() {
        return success(null);
    }

    public static <T> Result<T> error(int code, String message) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMessage(message);
        return r;
    }

    public static <T> Result<T> error(String message) {
        return error(500, message);
    }

    /** 分页专用，给上面Controller用 */
    public static <T> Result<List<T>> page(List<T> list, long total) {
        Result<List<T>> r = new Result<>();
        r.setCode(200);
        r.setMessage("success");
        r.setData(list);
        r.setTotal(total);
        return r;
    }
}
