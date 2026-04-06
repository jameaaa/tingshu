package com.atguigu.tingshu.album.service.impl;

import com.atguigu.tingshu.album.mapper.AlbumAttributeValueMapper;
import com.atguigu.tingshu.album.mapper.AlbumInfoMapper;
import com.atguigu.tingshu.album.mapper.AlbumStatMapper;
import com.atguigu.tingshu.album.mapper.TrackInfoMapper;
import com.atguigu.tingshu.album.service.AlbumAttributeValueService;
import com.atguigu.tingshu.album.service.AlbumInfoService;
import com.atguigu.tingshu.common.cache.GuiGuCache;
import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.common.constant.SystemConstant;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.rabbit.constant.MqConst;
import com.atguigu.tingshu.common.rabbit.service.RabbitService;
import com.atguigu.tingshu.model.album.AlbumAttributeValue;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.model.album.AlbumStat;
import com.atguigu.tingshu.model.album.TrackInfo;
import com.atguigu.tingshu.query.album.AlbumInfoQuery;
import com.atguigu.tingshu.vo.album.AlbumAttributeValueVo;
import com.atguigu.tingshu.vo.album.AlbumInfoVo;
import com.atguigu.tingshu.vo.album.AlbumListVo;
import com.atguigu.tingshu.vo.album.AlbumStatVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@SuppressWarnings({"all"})
public class AlbumInfoServiceImpl extends ServiceImpl<AlbumInfoMapper, AlbumInfo> implements AlbumInfoService {

	@Autowired
	private AlbumInfoMapper albumInfoMapper;

	@Autowired
	private AlbumAttributeValueMapper albumAttributeValueMapper;
    @Autowired
    private AlbumStatMapper albumStatMapper;

	@Autowired
	private AlbumAttributeValueService albumAttributeValueService;

	@Autowired
	private TrackInfoMapper trackInfoMapper;

	@Autowired
	private RabbitService rabbitService;

	@Autowired
	private RedisTemplate redisTemplate;

	@Transactional
	@Override
	public void saveAlbumInfo(AlbumInfoVo albumInfoVo) {
		AlbumInfo albumInfo = new AlbumInfo();
		BeanUtils.copyProperties(albumInfoVo,albumInfo);
//		TODO
		albumInfo.setUserId(1l);

		albumInfo.setStatus(SystemConstant.ALBUM_STATUS_PASS);
		String payType = albumInfo.getPayType();
		if (!SystemConstant.ALBUM_PAY_TYPE_FREE.equals(payType)){
			albumInfo.setTracksForFree(3);
		}
		albumInfoMapper.insert(albumInfo);

//		List<AlbumAttributeValueVo> albumAttributeValueVolist = albumInfoVo.getAlbumAttributeValueVoList();
//		if (!CollectionUtils.isEmpty(albumAttributeValueVolist)){
//			albumAttributeValueVolist.stream()
//					.forEach(albumAttributeValueVo->{
//						AlbumAttributeValue albumAttributeValue = new AlbumAttributeValue();
//						BeanUtils.copyProperties(albumAttributeValueVo,albumAttributeValue);
//						albumAttributeValue.setAlbumId(albumInfo.getId());
//						albumAttributeValueMapper.insert(albumAttributeValue);
//					});
//		}

		List<AlbumAttributeValueVo> albumAttributeValueVolist = albumInfoVo.getAlbumAttributeValueVoList();
		if (!CollectionUtils.isEmpty(albumAttributeValueVolist)){
			List<AlbumAttributeValue> attributeValuelist = albumAttributeValueVolist.stream()
					.map(albumAttributeValueVo -> {
						AlbumAttributeValue albumAttributeValue = new AlbumAttributeValue();
						BeanUtils.copyProperties(albumAttributeValueVo, albumAttributeValue);
						albumAttributeValue.setAlbumId(albumInfo.getId());
						return albumAttributeValue;
					}).collect(Collectors.toList());

			albumAttributeValueService.saveBatch(attributeValuelist);
		}


		this.saveAlbumStat(albumInfo.getId(),SystemConstant.ALBUM_STAT_PLAY);
		this.saveAlbumStat(albumInfo.getId(),SystemConstant.ALBUM_STAT_SUBSCRIBE);
		this.saveAlbumStat(albumInfo.getId(),SystemConstant.ALBUM_STAT_BROWSE);
		this.saveAlbumStat(albumInfo.getId(),SystemConstant.ALBUM_STAT_COMMENT);

		String isOpen = albumInfo.getIsOpen();
		if (isOpen.equals("1")){
			rabbitService.sendMessage(MqConst.EXCHANGE_ALBUM,
					MqConst.ROUTING_ALBUM_UPPER,
					albumInfo.getId());
		}
	}

	@Override
	public Page<AlbumListVo> selectAlumPage(Page<AlbumListVo> pageParam, AlbumInfoQuery albumInfoQuery) {
		return albumInfoMapper.selectUserAlbumPage(pageParam,albumInfoQuery);
	}

	@Override
	public void removeAlbumInfo(String removeId) {
//		1如果该专辑下有声音不能删
		LambdaQueryWrapper<TrackInfo> lambdaQueryWrapper = new LambdaQueryWrapper<>();
		lambdaQueryWrapper.eq(TrackInfo::getAlbumId,removeId);
		Long count = trackInfoMapper.selectCount(lambdaQueryWrapper);
		if (count>0)
			throw new  GuiguException(400,"该专辑下存在声音!");
//		2.1删除专辑基本信息
		albumInfoMapper.deleteById(removeId);
//		2.3删除专辑标签名称和标签值数据
		LambdaQueryWrapper<AlbumAttributeValue> lambdaQueryWrapper1 = new LambdaQueryWrapper<>();
		lambdaQueryWrapper1.eq(AlbumAttributeValue::getAlbumId,removeId);
		albumAttributeValueMapper.delete(lambdaQueryWrapper1);
//		2，3删除专辑状态stat
		LambdaQueryWrapper<AlbumStat> lambdaQueryWrapper2 = new LambdaQueryWrapper<>();
		lambdaQueryWrapper2.eq(AlbumStat::getAlbumId,removeId);
		albumStatMapper.delete(lambdaQueryWrapper2);

//		使用rabbitmq下架
		rabbitService.sendMessage(MqConst.EXCHANGE_ALBUM,
				MqConst.ROUTING_ALBUM_LOWER,removeId);
	}

//	@Override
//	public AlbumInfo getAlbumInfo(Long albumId) {
//		// "album:info:"+1
//		String albumKey = RedisConstant.ALBUM_INFO_PREFIX+albumId;
//		//1 根据redis里面key：专辑id查询redis
//		AlbumInfo albumInfo = (AlbumInfo) redisTemplate.opsForValue().get(albumKey);
//		//2 如果没有查询到数据
//		if (albumInfo==null){
//			String lockKey = RedisConstant.ALBUM_INFO_PREFIX+albumId+ ":lock";
//			String uuid = UUID.randomUUID().toString();
//			//				chang shi huo qu fen bu shi suo
//			Boolean ifAbsent = redisTemplate.opsForValue().setIfAbsent(lockKey, uuid,1, TimeUnit.MINUTES);
//			if (ifAbsent){
//				try {
//					AlbumInfo albumInfoData = getAlbumInfoData(albumId);
//					if (albumInfoData==null){
//						AlbumInfo albumInfo1 = new AlbumInfo();
//						redisTemplate.opsForValue().set(albumKey,albumInfo1,RedisConstant.ALBUM_TEMPORARY_TIMEOUT,TimeUnit.MINUTES);
//						return albumInfo1;
//					}
//					redisTemplate.opsForValue().set(albumKey,albumInfoData,10,TimeUnit.MINUTES);
//					return albumInfoData;
//				}finally {
//					delRedisKey(lockKey,uuid);
//				}
//			}else {
//					return getAlbumInfo(albumId);
//			}
//
//
//		}
//		//2.1 根据专辑id查询mysql，把数据返回，并且把数据放到redis里面
//		return albumInfo;
//	}



	// 解锁
	private void delRedisKey(String lockKey, String uuid) {
		DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>();
		String script = "if redis.call(\"get\",KEYS[1]) == ARGV[1]\n" +
				"then\n" +
				"    return redis.call(\"del\",KEYS[1])\n" +
				"else\n" +
				"    return 0\n" +
				"end";
		redisScript.setScriptText(script);
		redisScript.setResultType(Long.class);
		redisTemplate.execute(redisScript, Arrays.asList(lockKey), uuid);
	}

	@GuiGuCache(prefix = "album:info:")
	@Override
	public AlbumInfo getAlbumInfo(Long albumId) {
			return getAlbumInfoData(albumId);
	}

//	查询mysql
	public AlbumInfo getAlbumInfoData(Long albumId) {
//		1根据专辑id获取基本的专辑信息
		AlbumInfo albumInfo = albumInfoMapper.selectById(albumId);
//		2根据专辑id获取标签属性
		LambdaQueryWrapper<AlbumAttributeValue> lambdaQueryWrapper = new LambdaQueryWrapper<>();
		lambdaQueryWrapper.eq(AlbumAttributeValue::getAlbumId,albumId);
		List<AlbumAttributeValue> albumAttributeValues = albumAttributeValueMapper.selectList(lambdaQueryWrapper);
//		3把获取标签数据的list集合封装到专辑对象里
		albumInfo.setAlbumAttributeValueVoList(albumAttributeValues);
		return albumInfo;
	}


	@Transactional
	@Override
	public void updateAlbumInfo(Long albumId, AlbumInfoVo albumInfoVo) {
//		1根据专辑id修改专辑信息
		AlbumInfo albumInfo = albumInfoMapper.selectById(albumId);
		BeanUtils.copyProperties(albumInfoVo,albumInfo);
		albumInfoMapper.updateById(albumInfo);
//		2.删掉专辑id对应的标签名称和信息
		LambdaQueryWrapper<AlbumAttributeValue> lambdaQueryWrapper = new LambdaQueryWrapper<>();
		lambdaQueryWrapper.eq(AlbumAttributeValue::getAlbumId,albumId);
		albumAttributeValueMapper.delete(lambdaQueryWrapper);
//		3.添加新的专辑标签

		List<AlbumAttributeValueVo> list = albumInfoVo.getAlbumAttributeValueVoList();
		if (!CollectionUtils.isEmpty(list)){
			list.stream().forEach(albumAttributeValueVo -> {
				AlbumAttributeValue albumAttributeValue = new AlbumAttributeValue();
				BeanUtils.copyProperties(albumAttributeValueVo,albumAttributeValue);
				albumAttributeValue.setAlbumId(albumId);
				albumAttributeValueMapper.insert(albumAttributeValue);
			});
		}
	}

	@Override
	public List<AlbumInfo> findUserAllAlbumList(Long userId) {
		Page<AlbumInfo> albumInfoPage = new Page<>(1, 100);

		LambdaQueryWrapper<AlbumInfo> lambdaQueryWrapper = new LambdaQueryWrapper<>();
		lambdaQueryWrapper.eq(AlbumInfo::getUserId,userId);
		lambdaQueryWrapper.select(AlbumInfo::getId,AlbumInfo::getAlbumTitle);
		Page<AlbumInfo> albumInfoPage1 = albumInfoMapper.selectPage(albumInfoPage, lambdaQueryWrapper);

		List<AlbumInfo> records = albumInfoPage1.getRecords();

		return records;
	}

	@Override
	public Map<String, Object> getAlbumInfoStat(Long albumId) {
		return albumStatMapper.getAlbumInfoStat(albumId);
	}

//	获取专辑属性列表
	@Override
	public List<AlbumAttributeValue> findAlbumAttributeValueByAlbumId(Long albumId) {
		LambdaQueryWrapper<AlbumAttributeValue> wrapper = new LambdaQueryWrapper<>();
		wrapper.eq(AlbumAttributeValue::getAlbumId,albumId);
		List<AlbumAttributeValue> albumAttributeValues = albumAttributeValueMapper.selectList(wrapper);
		return albumAttributeValues;
	}

	@Override
	public AlbumStatVo getAlbumStatVoByAlbumId(Long albumId) {
		return albumStatMapper.getAlbumStatVoByAlbumId(albumId);
	}

	public void saveAlbumStat(Long albumId,String statType){
		AlbumStat albumStat = new AlbumStat();
		albumStat.setAlbumId(albumId);
		albumStat.setStatType(statType);
		albumStat.setStatNum(0);
		albumStatMapper.insert(albumStat);
	}


	@Autowired
	private RedissonClient redissonClient;

	//使用Redisson实现分布式锁
	public AlbumInfo getAlbumInfoRedisson(Long albumId) throws Exception {
		String albumKey = RedisConstant.ALBUM_INFO_PREFIX+albumId;
		//1 查询redis
		AlbumInfo albumInfo =
				(AlbumInfo)redisTemplate.opsForValue().get(albumKey);

		//2 如果没有查询，查询mysql，返回数据，放到redis里面
		if(albumInfo == null) {
			// 缓存击穿问题，添加分布式锁
			String lockKey = RedisConstant.ALBUM_INFO_PREFIX+albumId+ ":lock";
			//获取锁对象
			RLock rLock  = redissonClient.getLock(lockKey);
			//加锁
			boolean tryLock = rLock.tryLock(3,5,TimeUnit.SECONDS);
			if(tryLock) { //加锁成功
				try {
					AlbumInfo albumInfoData = this.getAlbumInfoData(albumId);

					redisTemplate.opsForValue().set(albumKey,albumInfoData,
							10,TimeUnit.MINUTES);
					return albumInfoData;
				}finally {
					//解锁
					rLock.unlock();
				}

			} else {
				//自旋
				this.getAlbumInfoRedisson(albumId);
			}
		} else {
			//3 如果查询到数据，直接返回
			return albumInfo;
		}
		return null;
	}

}
