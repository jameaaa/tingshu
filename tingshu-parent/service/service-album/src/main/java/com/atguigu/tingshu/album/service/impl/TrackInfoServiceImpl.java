package com.atguigu.tingshu.album.service.impl;

import com.atguigu.tingshu.album.mapper.AlbumInfoMapper;
import com.atguigu.tingshu.album.mapper.TrackInfoMapper;
import com.atguigu.tingshu.album.mapper.TrackStatMapper;
import com.atguigu.tingshu.album.service.TrackInfoService;
import com.atguigu.tingshu.album.service.VodService;
import com.atguigu.tingshu.common.constant.SystemConstant;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.result.ResultCodeEnum;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.model.album.TrackInfo;
import com.atguigu.tingshu.model.album.TrackStat;
import com.atguigu.tingshu.query.album.TrackInfoQuery;
import com.atguigu.tingshu.vo.album.TrackInfoVo;
import com.atguigu.tingshu.vo.album.TrackListVo;
import com.atguigu.tingshu.vo.album.TrackMediaInfoVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

	private void saveTrackStat(Long trackId, String trackType) { // no usages
		TrackStat trackStat = new TrackStat();
		trackStat.setTrackId(trackId);
		trackStat.setStatType(trackType);
		trackStat.setStatNum(0);

		// Extract Surround 位置
		this.trackStatMapper.insert(trackStat);
	}
}
