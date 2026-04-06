package com.atguigu.tingshu.album.api;

import com.atguigu.tingshu.album.service.AlbumInfoService;
import com.atguigu.tingshu.common.constant.RedisConstant;
import com.atguigu.tingshu.common.execption.GuiguException;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.common.util.AuthContextHolder;
import com.atguigu.tingshu.model.album.AlbumAttributeValue;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.query.album.AlbumInfoQuery;
import com.atguigu.tingshu.vo.album.AlbumInfoVo;
import com.atguigu.tingshu.vo.album.AlbumListVo;
import com.atguigu.tingshu.vo.album.AlbumStatVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "专辑管理")
@RestController
@RequestMapping("api/album/albumInfo")
@SuppressWarnings({"all"})
public class AlbumInfoApiController {

	@Autowired
	private AlbumInfoService albumInfoService;

	@Operation(summary = "查询所有专辑接口")
	@GetMapping("findUserAllAlbumList")
	public Result findUserAllAlbumList(){
		Long userId = 1l;
		List<AlbumInfo> result = albumInfoService.findUserAllAlbumList(userId);
		return Result.ok(result);
	}

	@PutMapping("updateAlbumInfo/{albumId}")
	public Result updateAlbumInfo(@PathVariable Long albumId,
								  @RequestBody @Validated AlbumInfoVo albumInfoVo){
		albumInfoService.updateAlbumInfo(albumId,albumInfoVo);
		return Result.ok();
	}

//	根据专辑id获取专辑信息
	@Autowired
	private RedissonClient redissonClient;
	@GetMapping("getAlbumInfo/{albumId}")
	public Result<AlbumInfo> getAlbumInfo(@PathVariable Long albumId){
		RBloomFilter<Object> bloomFilter = redissonClient.getBloomFilter(RedisConstant.ALBUM_BLOOM_FILTER);
		if (!bloomFilter.contains(albumId)){
			throw new GuiguException(228,"专辑不存在！");
		}
		AlbumInfo albumInfo =albumInfoService.getAlbumInfo(albumId);
		return Result.ok(albumInfo);
	}

	@DeleteMapping("removeAlbumInfo/{removeId}")
	public Result removeAlbumInfo(@PathVariable String removeId){
		albumInfoService.removeAlbumInfo(removeId);
		return Result.ok();
	}

	@PostMapping("findUserAlbumPage/{page}/{limit}")
	public Result findUserAlbumPage(@PathVariable Long page,
									@PathVariable Long limit,
									@RequestBody AlbumInfoQuery albumInfoQuery){
		Page<AlbumListVo> pageParam = new Page<>(page, limit);
		albumInfoQuery.setUserId(1l);
		Page<AlbumListVo> result = albumInfoService.selectAlumPage(pageParam,albumInfoQuery);
		return Result.ok(result);
	}

	@PostMapping("saveAlbumInfo")
	public Result saveAlbumInfo(@RequestBody @Validated AlbumInfoVo albumInfoVo){
		albumInfoService.saveAlbumInfo(albumInfoVo);
		return Result.ok();
	}

	//远程调用：根据专辑id获取四个统计数据
	@GetMapping("getAlbumInfoStat/{albumId}")
	public Result getAlbumInfoStat(@PathVariable Long albumId) {
		Map<String,Object> map = albumInfoService.getAlbumInfoStat(albumId);
		return Result.ok(map);
	}

//	 根据专辑Id 获取到专辑属性列表
	@Operation(summary = "获取专辑属性值列表")
	@GetMapping("findAlbumAttributeValue/{albumId}")
	public Result<List<AlbumAttributeValue>>
	findAlbumAttributeValue(@PathVariable Long albumId) {
		// 获取到专辑属性集合
		List<AlbumAttributeValue> albumAttributeValueList =
				albumInfoService.findAlbumAttributeValueByAlbumId(albumId);
		return Result.ok(albumAttributeValueList);
	}

	/**
	 * 根据专辑Id 获取到统计信息
	 * @param albumId
	 * @return
	 */
	@Operation(summary = "获取到专辑统计信息")
	@GetMapping("/getAlbumStatVo/{albumId}")
	public Result<AlbumStatVo> getAlbumStatVo(@PathVariable Long albumId){
		// 获取服务层方法
		AlbumStatVo albumStatVo =
				this.albumInfoService.getAlbumStatVoByAlbumId(albumId);
		return Result.ok(albumStatVo);
	}
}

