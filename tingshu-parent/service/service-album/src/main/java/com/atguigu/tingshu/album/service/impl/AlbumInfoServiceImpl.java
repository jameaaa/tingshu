package com.atguigu.tingshu.album.service.impl;

import com.atguigu.tingshu.album.mapper.AlbumAttributeValueMapper;
import com.atguigu.tingshu.album.mapper.AlbumInfoMapper;
import com.atguigu.tingshu.album.mapper.AlbumStatMapper;
import com.atguigu.tingshu.album.service.AlbumAttributeValueService;
import com.atguigu.tingshu.album.service.AlbumInfoService;
import com.atguigu.tingshu.common.constant.SystemConstant;
import com.atguigu.tingshu.model.album.AlbumAttributeValue;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.model.album.AlbumStat;
import com.atguigu.tingshu.vo.album.AlbumAttributeValueVo;
import com.atguigu.tingshu.vo.album.AlbumInfoVo;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;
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
	}
	public void saveAlbumStat(Long albumId,String statType){
		AlbumStat albumStat = new AlbumStat();
		albumStat.setAlbumId(albumId);
		albumStat.setStatType(statType);
		albumStat.setStatNum(0);
		albumStatMapper.insert(albumStat);
	}
}
