package com.atguigu.tingshu.search.service.impl;

import com.atguigu.tingshu.album.client.AlbumInfoFeignClient;
import com.atguigu.tingshu.album.client.CategoryFeignClient;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.model.album.BaseCategoryView;
import com.atguigu.tingshu.search.service.ItemService;
import com.atguigu.tingshu.user.client.UserInfoFeignClient;
import com.atguigu.tingshu.vo.album.AlbumStatVo;
import com.atguigu.tingshu.vo.user.UserInfoVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@SuppressWarnings({"all"})
public class ItemServiceImpl implements ItemService {

    @Autowired
    private AlbumInfoFeignClient albumInfoFeignClient;

    @Autowired
    private UserInfoFeignClient userInfoFeignClient;

    @Autowired
    private CategoryFeignClient categoryFeignClient;

    @Override
    public Map<String, Object> getItem(Long albumId) {
        Map<String,Object> map = new HashMap<>();
        CompletableFuture<AlbumInfo> CompletableFuture1 = CompletableFuture.supplyAsync(() -> {
            Result<AlbumInfo> albumInfoResult = albumInfoFeignClient.getAlbumInfo(albumId);
            AlbumInfo albumInfo = albumInfoResult.getData();
            Assert.notNull(albumInfo,"专辑为空！！");
            map.put("albumInfo",albumInfo);
            return albumInfo;
        });

        CompletableFuture<Void> CompletableFuture2 = CompletableFuture1.thenAcceptAsync(albumInfo -> {
            Long category3Id = albumInfo.getCategory3Id();
            Result<BaseCategoryView> categoryViewResult = categoryFeignClient.getCategoryView(category3Id);
            BaseCategoryView categoryView = categoryViewResult.getData();
            Assert.notNull(categoryView, "分类数据为空");
            map.put("baseCategoryView", categoryView);
        });

        //3 根据专辑id获取四个统计数据
        CompletableFuture<Void> completableFuture3 = CompletableFuture.runAsync(() -> {
            Result<AlbumStatVo> albumStatVoResult =
                    albumInfoFeignClient.getAlbumStatVo(albumId);
            AlbumStatVo albumStatVo = albumStatVoResult.getData();
            Assert.notNull(albumStatVo, "统计数据为空");
            //封装map
            map.put("albumStatVo", albumStatVo);
        });

        //4 根据用户id获取用户信息
        CompletableFuture<Void> completableFuture4 =
                CompletableFuture1.thenAcceptAsync(albumInfo -> {
                    Result<UserInfoVo> userInfoVoResult =
                            userInfoFeignClient.getUserInfoVo(albumInfo.getUserId());
                    UserInfoVo userInfoVo = userInfoVoResult.getData();
                    Assert.notNull(userInfoVo, "用户数据为空");
                    map.put("announcer", userInfoVo);
                });

        CompletableFuture.allOf(CompletableFuture1,completableFuture3,completableFuture4,CompletableFuture2).join();

        return map;
    }
}
