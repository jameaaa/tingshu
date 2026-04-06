package com.atguigu.tingshu;

import com.atguigu.tingshu.album.service.AlbumInfoService;
import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.model.album.AlbumInfo;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

import java.util.List;

@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class ServiceAlbumApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(ServiceAlbumApplication.class, args);
    }


    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private AlbumInfoService albumInfoService;

    /**
     * Spring Boot应用初始化后会执行一次该方法
     */
    @Override
    public void run(String... args) throws Exception {
        // 1 创建布隆过滤器
        RBloomFilter<Object> bloomFilter =
                redissonClient.getBloomFilter(RedisConstant.ALBUM_BLOOM_FILTER);

        // 2 设置布隆过滤器预计元素个数和期望误判率
        bloomFilter.tryInit(100000, 0.01);

        // 3 查询所有专辑id，把所有专辑id放到布隆过滤器里面
        List<AlbumInfo> list = albumInfoService.list();
        for (AlbumInfo albumInfo : list) {
            Long albumId = albumInfo.getId();
            // 把 albumId 放到布隆过滤器
            bloomFilter.add(albumId);
        }
    }
}
