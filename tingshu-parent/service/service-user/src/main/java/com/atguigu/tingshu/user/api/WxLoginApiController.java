package com.atguigu.tingshu.user.api;

import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.bean.WxMaJscode2SessionResult;
import com.atguigu.tingshu.common.login.GuiguLogin;
import com.atguigu.tingshu.common.rabbit.constant.MqConst;
import com.atguigu.tingshu.common.rabbit.service.RabbitService;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.common.util.AuthContextHolder;
import com.atguigu.tingshu.model.user.UserInfo;
import com.atguigu.tingshu.user.service.UserInfoService;
import com.atguigu.tingshu.vo.user.UserInfoVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.error.WxErrorException;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Tag(name = "微信授权登录接口")
@RestController
@RequestMapping("/api/user/wxLogin")
@Slf4j
public class WxLoginApiController {

    @Autowired
    private UserInfoService userInfoService;

    @Autowired
    private WxMaService wxMaService;
    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    private RabbitService rabbitService;


    @GetMapping("/wxLogin/{code}")
    public Result wxLogin(@PathVariable("code") String code) throws WxErrorException {
        WxMaJscode2SessionResult sessionInfo = wxMaService.getUserService().getSessionInfo(code);
        String openid = sessionInfo.getOpenid();

        LambdaQueryWrapper<UserInfo> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(UserInfo::getWxOpenId,openid);
        UserInfo userInfo = userInfoService.getOne(lambdaQueryWrapper);

        if (userInfo == null){
            userInfo = new UserInfo();
            userInfo.setNickname("听友"+System.currentTimeMillis());
            userInfo.setAvatarUrl("https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRNFLDPolx-WFDxajAN3uNfaxOg2mKrteggLUEOD4ou98LpnmfSlnk77VQdkURpbmrt9M5Sl5GZCBmvCVgTB9HBrba_SL6GukpTV-gGkkpT&s=10");
            userInfo.setWxOpenId(openid);
            userInfoService.save(userInfo);

            rabbitService.sendMessage(MqConst.EXCHANGE_USER,MqConst.ROUTING_USER_REGISTER,userInfo.getId());
        }


        String token = UUID.randomUUID().toString().replaceAll("-","");
        redisTemplate.opsForValue().set(token,userInfo,30, TimeUnit.MINUTES);

        HashMap<String,String> map =new HashMap<>();
        map.put("token",token);
        return Result.ok(map);
    }

    @GuiguLogin
    @GetMapping("getUserInfo")
    public Result getUserInfo() {
        //获取当前登录用户id
        Long userId = AuthContextHolder.getUserId();
        UserInfo userInfo = userInfoService.getById(userId);

        //  创建UserInfoVo 对象
        UserInfoVo userInfoVo = new UserInfoVo();
        //  属性拷贝
        BeanUtils.copyProperties(userInfo,userInfoVo);

        return Result.ok(userInfoVo);
    }

    @GuiguLogin
    @Operation(summary = "更新用户信息")
    @PostMapping("updateUser")
    public Result updateUser(@RequestBody UserInfoVo userInfoVo){
        //  获取到用户Id
        Long userId = AuthContextHolder.getUserId();

        UserInfo userInfo = new UserInfo();
        userInfo.setId(userId);
        userInfo.setNickname(userInfoVo.getNickname());
        userInfo.setAvatarUrl(userInfoVo.getAvatarUrl());

        //  执行更新方法
        userInfoService.updateById(userInfo);
        return Result.ok();
    }
}
