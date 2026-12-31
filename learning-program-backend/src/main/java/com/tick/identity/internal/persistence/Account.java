package com.tick.identity.internal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 用户账号，对应 db_account。role 取值 user / admin；
 * points 为早期遗留字段，有效积分以 db_account_points 为准。
 */
@Data
@TableName(value = "db_account", autoResultMap = true)
public class Account {
    @TableId(type = IdType.AUTO)
    Integer id;
    String username;
    String password;
    String email;
    String phone;
    String bio;
    String avatar;
    String role;
    Integer points;
    @TableField("totp_secret")
    String totpSecret;
    @TableField("totp_enabled")
    Boolean totpEnabled;
    @TableField("register_time")
    Date registerDate;

    public Account(Integer id, String username, String password, String email,
                   String phone, String bio, String role, Date registerDate) {
        this(id, username, password, email, phone, bio, null, role, 0, null, false, registerDate);
    }

    public Account(Integer id, String username, String password, String email,
                   String phone, String bio, String role, Integer points, Date registerDate) {
        this(id, username, password, email, phone, bio, null, role, points, null, false, registerDate);
    }

    // 参数顺序必须与 db_account 查询列顺序一致，MyBatis 按构造器自动映射结果集
    public Account(Integer id, String username, String password, String email,
                   String phone, String bio, String avatar, String role, Integer points,
                   String totpSecret, Boolean totpEnabled, Date registerDate) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.email = email;
        this.phone = phone;
        this.bio = bio;
        this.avatar = avatar;
        this.role = role;
        this.points = points;
        this.totpSecret = totpSecret;
        this.totpEnabled = totpEnabled;
        this.registerDate = registerDate;
    }

    public Account(Integer id, String username, String password, String email, String role, Date registerDate) {
        this(id, username, password, email, null, null, role, registerDate);
    }
}
