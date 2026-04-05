package com.atguigu.tingshu.album.service.impl;

import com.atguigu.tingshu.album.mapper.AlbumInfoMapper;
import com.atguigu.tingshu.album.mapper.TrackInfoMapper;
import com.atguigu.tingshu.album.mapper.TrackStatMapper;
import com.atguigu.tingshu.album.service.TrackInfoService;
import com.atguigu.tingshu.album.service.VodService;
import com.atguigu.tingshu.common.constant.SystemConstant;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.common.result.ResultCodeEnum;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.model.album.TrackInfo;
import com.atguigu.tingshu.model.album.TrackStat;
import com.atguigu.tingshu.query.album.TrackInfoQuery;
import com.atguigu.tingshu.user.client.UserInfoFeignClient;
import com.atguigu.tingshu.vo.album.*;
import com.atguigu.tingshu.vo.user.UserInfoVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@SuppressWarnings({"all"})
public class TrackInfoServiceImpl extends ServiceImpl<TrackInfoMapper, TrackInfo> implements TrackInfoService {

	@Autowired
	private TrackInfoMapper trackInfoMapper;

	@Autowired
	private VodService vodService;

	@Autowired
	private AlbumInfoMapper albumInfoMapper;

	@Autowired
	private TrackStatMapper trackStatMapper;



	@Override
	public void saveTrackInfo(TrackInfoVo trackInfoVo) {
		TrackInfo trackInfo = new TrackInfo();
		BeanUtils.copyProperties(trackInfoVo,trackInfo);
		trackInfo.setUserId(1l);
		LambdaQueryWrapper<TrackInfo> lambdaQueryWrapper = new LambdaQueryWrapper<>();
		lambdaQueryWrapper.eq(TrackInfo::getAlbumId,trackInfo.getAlbumId());
		lambdaQueryWrapper.orderByDesc(TrackInfo::getId);
		lambdaQueryWrapper.select(TrackInfo::getOrderNum);
		lambdaQueryWrapper.last(" limit 1");
		TrackInfo trackInfo_orderNumber = trackInfoMapper.selectOne(lambdaQueryWrapper);
		int orderNum=1;
		if (trackInfo_orderNumber!=null)
			orderNum=trackInfo_orderNumber.getOrderNum()+1;

		trackInfo.setOrderNum(orderNum);

		vodService.getmediaInfoByFileId(trackInfoVo.getMediaFileId());

//		获取腾讯云里面的信息
		TrackMediaInfoVo trackMediaInfoVo = vodService.getmediaInfoByFileId(trackInfoVo.getMediaFileId());

		trackInfo.setMediaDuration(trackMediaInfoVo.getDuration());
		trackInfo.setMediaSize(trackMediaInfoVo.getSize());
		trackInfo.setMediaUrl(trackMediaInfoVo.getMediaUrl());
		trackInfo.setMediaType(trackMediaInfoVo.getType());
		trackInfoMapper.insert(trackInfo);

		AlbumInfo albumInfo = albumInfoMapper.selectById(trackInfoVo.getAlbumId());
		Integer includeTrackCount = albumInfo.getIncludeTrackCount();
		albumInfo.setIncludeTrackCount(includeTrackCount+1);
		albumInfoMapper.updateById(albumInfo);

		this.saveTrackStat(trackInfo.getId(), SystemConstant.TRACK_STAT_PLAY);
		this.saveTrackStat(trackInfo.getId(), SystemConstant.TRACK_STAT_COLLECT);
		this.saveTrackStat(trackInfo.getId(), SystemConstant.TRACK_STAT_PRAISE);
		this.saveTrackStat(trackInfo.getId(), SystemConstant.TRACK_STAT_COMMENT);

	}

	@Override
	public IPage<TrackListVo> findUserTrackPage(Page<TrackListVo> pageParam, TrackInfoQuery trackInfoQuery) {

		return trackInfoMapper.selectUserTrackPage(pageParam,trackInfoQuery);
	}

	@Transactional
	@Override
	public void removeTrackInfo(Long trackId) {
		TrackInfo trackInfo = trackInfoMapper.selectById(trackId);
		trackInfoMapper.deleteById(trackId);
		Long albumId = trackInfo.getAlbumId();
		AlbumInfo albumInfo = albumInfoMapper.selectById(albumId);
		Integer includeTrackCount = albumInfo.getIncludeTrackCount();
		albumInfo.setIncludeTrackCount(includeTrackCount-1);
		albumInfoMapper.updateById(albumInfo);


		LambdaQueryWrapper<TrackStat> lambdaQueryWrapper = new LambdaQueryWrapper<>();
		lambdaQueryWrapper.eq(TrackStat::getTrackId,trackId);
		trackStatMapper.delete(lambdaQueryWrapper);

		vodService.removeTrack(trackInfo.getMediaFileId());

	}

	@Override
	public void updateTrackInfo(Long trackId, TrackInfoVo trackInfoVo) {
//1 根据trackId获取声音原始数据
		TrackInfo trackInfo = trackInfoMapper.selectById(trackId);
		//获取原始的音频文件id fileid
		String mediaFileId_database = trackInfo.getMediaFileId();
		//设置修改值
		BeanUtils.copyProperties(trackInfoVo, trackInfo);
		//判断声音文件是否修改
		//把前端传递过来的mediaFileId 和 数据库存储的mediaFileId进行比较
		if(!trackInfoVo.getMediaFileId().equals(mediaFileId_database)) {
			//重新调用腾讯云方法，根据新的mediaFileId查询音频文件最新信息
			TrackMediaInfoVo trackMediaInfoVo =
					vodService.getmediaInfoByFileId(trackInfoVo.getMediaFileId());
			if (null==trackMediaInfoVo){
				// 抛出异常
				throw new GuiguException(ResultCodeEnum.VOD_FILE_ID_ERROR);
			}
			//最新获取音频信息设置到trackInfo
			trackInfo.setMediaUrl(trackMediaInfoVo.getMediaUrl());
			trackInfo.setMediaType(trackMediaInfoVo.getType());
			trackInfo.setMediaDuration(trackMediaInfoVo.getDuration());
			trackInfo.setMediaSize(trackMediaInfoVo.getSize());

			//删除之前声音文件
			vodService.removeTrack(mediaFileId_database);
		}

		//调用方法修改
		trackInfoMapper.updateById(trackInfo);
	}

	@Autowired
	private UserInfoFeignClient userInfoFeignClient;

	@Override
	public IPage<AlbumTrackListVo> findAlbumTrackPage(Page<AlbumTrackListVo> pageParam, Long albumId, Long userId) {
		//根据专辑id分页查询得到数据
		IPage<AlbumTrackListVo> pageInfo =
				trackInfoMapper.findAlbumTrackPage(pageParam,albumId);
		List<AlbumTrackListVo> albumTrackListVos = pageInfo.getRecords();

		//根据专辑id获取专辑信息
		AlbumInfo albumInfo = albumInfoMapper.selectById(albumId);
		Assert.notNull(albumInfo,"专辑数据为空");
		////付费类型: 0101-免费、0102-vip免费、0103-付费
		String payType = albumInfo.getPayType();

		//1 根据userId判断当前是否登录
		//1.1 如果userId==null，当前没有进行登录
		if(userId == null) {
			// 如果专辑免费直接观看
			// 如果专辑不是免费的，根据tracks_for_free去掉试听集数，其他的是收费的
			//付费类型: 0101-免费、0102-vip免费、0103-付费
			if(!"0101".equals(payType)) {
				//获取专辑所有声音集合
				List<AlbumTrackListVo> allAlbumTrackList = pageInfo.getRecords();
				//获取专辑试听集数
				Integer tracksForFree = albumInfo.getTracksForFree();
				//从所有声音集合过滤掉试听集数,声音表有order_num排序 order_num>试听集数
				List<AlbumTrackListVo> trackListVoList =
						allAlbumTrackList.stream().filter(albumTrackListVo ->
										albumTrackListVo.getOrderNum().intValue()>tracksForFree)
								.collect(Collectors.toList());
				//trackListVoList集合每个对象中 isShowPaidMark = true
				if(!CollectionUtils.isEmpty(trackListVoList)) {
					trackListVoList.forEach(albumTrackListVo -> {
						//	显示付费通知
						// isShowPaidMark=flase免费的  isShowPaidMark=true收费的
						albumTrackListVo.setIsShowPaidMark(true);
					});
				}
			}
		} else {  //1.2 如果登录状态
			boolean isNeedPaid = false;

			//付费类型: 0101-免费、0102-vip免费、0103-付费
			//判断如果专辑vip免费的
			if("0102".equals(payType)) {
				// 根据当前登录的用户id获取用户信息，判断用户是否开通vip
				// 如果用户没有开通vip，     收费
				Result<UserInfoVo> userInfoVoResult =
						userInfoFeignClient.getUserInfoVo(userId);
				UserInfoVo userInfoVo = userInfoVoResult.getData();
				Assert.notNull(userInfoVo,"用户信息为空");
				Integer isVip = userInfoVo.getIsVip();
				if (isVip.intValue() == 0){
					isNeedPaid = true;
				}

				//* 如果用户开通VIP但是过期了，收费
				Date vipExpireTime = userInfoVo.getVipExpireTime();
				if(isVip.intValue() == 1 && vipExpireTime.before(new Date())) {
					isNeedPaid = true;
				}
			} else if("0103".equals(payType)){ //0103-付费
				isNeedPaid = true;
			}

			//判断如果专辑付费 收费
			if(isNeedPaid) {
				//* 判断当前用户是否购买专辑，购买过，免费
				// 如果用户购买整个专辑，专辑里面所有声音免费
				// 如果用户只是购买了专辑某些声音，购买的声音免费的，其他收费
				//获取排除试听声音列表
				List<AlbumTrackListVo> albumTrackNeedPaidListVoList =
						pageInfo.getRecords().stream()
								.filter(albumTrackListVo ->
										albumTrackListVo.getOrderNum().intValue() > albumInfo.getTracksForFree())
								.collect(Collectors.toList());

				if(!CollectionUtils.isEmpty(albumTrackNeedPaidListVoList)) {
					//albumTrackNeedPaidListVoList获取所有声音id
					List<Long> trackIdList =
							albumTrackNeedPaidListVoList.stream()
									.map(AlbumTrackListVo::getTrackId).collect(Collectors.toList());

					//远程调用接口，查询用户购买过的专辑或者声音
					//[1,2,3,4]
					Result<Map<Long, Integer>> mapResult =
							userInfoFeignClient
									.userIsPaidTrack(albumId,trackIdList);
					//map的key是声音id  value：1购买过  0没有购买过
					Map<Long, Integer> map = mapResult.getData();
					Assert.notNull(map,"为空");
					//albumTrackNeedPaidListVoList集合，声音id比较，1：isShowPaidMark = false
					albumTrackNeedPaidListVoList.forEach(albumTrackListVo -> {
						Long trackId = albumTrackListVo.getTrackId();

						/*Integer mark = map.get(trackId);
						if(mark == 1) {//购买过
							albumTrackListVo.setIsShowPaidMark(false);
						} else if(mark==0) { //没有买过
							albumTrackListVo.setIsShowPaidMark(true);
						}*/

						boolean isMark = map.get(trackId)==1?false:true;
						albumTrackListVo.setIsShowPaidMark(isMark);
					});
				}
			}
		}
		return pageInfo;
	}

	//更新声音播放量
	@Override
	public void updateStat(TrackStatMqVo trackStatMqVo) {
		Long trackId = trackStatMqVo.getTrackId();
		Integer count = trackStatMqVo.getCount();
		String statType = trackStatMqVo.getStatType();

		//根据声音id+ 0701获取数据
		LambdaQueryWrapper<TrackStat> wrapper = new LambdaQueryWrapper<>();
		wrapper.eq(TrackStat::getTrackId, trackId);
		wrapper.eq(TrackStat::getStatType, statType);
		TrackStat trackStat = trackStatMapper.selectOne(wrapper);

		//设置修改值
		trackStat.setStatNum(trackStat.getStatNum() + count);

		//调用方法更新
		trackStatMapper.updateById(trackStat);
	}

	private void saveTrackStat(Long trackId, String trackType) { // no usages
		TrackStat trackStat = new TrackStat();
		trackStat.setTrackId(trackId);
		trackStat.setStatType(trackType);
		trackStat.setStatNum(0);

		// Extract Surround 位置
		this.trackStatMapper.insert(trackStat);
	}
}
