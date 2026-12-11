package com.example.java_chatroom.api;

import com.example.java_chatroom.model.User;
import com.example.java_chatroom.model.UserMapper;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
public class UserAPI {
    @Resource
    UserMapper userMapper;

    @PostMapping("/login")
    @ResponseBody
    public Object login(String username, String password, HttpServletRequest req) {
        // 1. 先去数据库中查查, 看 username 能否找到对应的 user 对象
        //    如果能找到则看一下密码是否匹配
        User user = userMapper.selectByName(username);
        if (user == null || !user.getPassword().equals(password)) {
            // 这俩条件具备一个, 就是登录失败!! 同时返回一个空的对象即可.
            System.out.println("登录失败! 用户名或者密码错误! " + user);
            return new User();
        }

        // 2. 如果都匹配, 登录成功! 创建会话!!
        HttpSession session = req.getSession(true);
        session.setAttribute("user", user);
        // 在返回之前, 把 password 给干掉. 避免返回不必要的信息.
        user.setPassword("");
        return user;
    }

    @PostMapping("/register")
    @ResponseBody
    public Object register(String username, String password) {
        User user = null;
        try {
            user = new User();
            user.setUsername(username);
            user.setPassword(password);
            int ret = userMapper.insert(user);
            System.out.println("注册 ret: " + ret);
            user.setPassword("");
        } catch (DuplicateKeyException e) {
            // 如果 insert 方法抛出上述异常, 说明名字重复了. 注册失败.
            user = new User();
            System.out.println("注册失败! username = " + username);
        }
        return user;
    }

    @GetMapping("/userInfo")
    @ResponseBody
    public Object getUserInfo(HttpServletRequest req) {
        // 1. 先从请求中获取到会话
        HttpSession session = req.getSession(false);
        if (session == null) {
            // 会话不存在, 用户尚未登录. 此时返回一个空的对象即可.
            System.out.println("[getUserInfo] 当前获取不到 session 对象!");
            return new User();
        }
        // 2. 从会话中获取到之前保存的用户对象.
        User user = (User) session.getAttribute("user");
        if (user == null) {
            System.out.println("[getUserInfo] 当前获取不到 user 对象!");
            return new User();
        }
        user.setPassword("");
        return user;
    }

    // 修改密码: 必须已经登录, 并且旧密码正确.
    // 成功后让当前登录失效, 用户需要用新密码重新登录.
    // 返回 {"ok": true} 或者 {"ok": false, "reason": "失败原因"}
    @PostMapping("/changePassword")
    @ResponseBody
    public Object changePassword(String oldPassword, String newPassword, HttpServletRequest req) {
        Map<String, Object> result = new HashMap<>();
        result.put("ok", false);
        // 1. 先确认用户已经登录
        HttpSession session = req.getSession(false);
        User loginUser = session == null ? null : (User) session.getAttribute("user");
        if (loginUser == null) {
            result.put("reason", "当前用户未登录");
            return result;
        }
        // 2. 校验新密码. 数据库里 password 字段最长 20 位.
        if (newPassword == null || newPassword.length() < 6 || newPassword.length() > 20) {
            result.put("reason", "新密码长度要在 6 到 20 位之间");
            return result;
        }
        // 3. 校验旧密码. 会话里保存的 user 对象在登录时已经把密码清空了, 所以要回数据库里查.
        User user = userMapper.selectByName(loginUser.getUsername());
        if (user == null || !user.getPassword().equals(oldPassword)) {
            result.put("reason", "旧密码错误");
            return result;
        }
        if (newPassword.equals(oldPassword)) {
            result.put("reason", "新密码不能和旧密码相同");
            return result;
        }
        // 4. 修改密码, 并让当前登录失效
        userMapper.updatePassword(user.getUserId(), newPassword);
        session.invalidate();
        result.put("ok", true);
        return result;
    }
}

