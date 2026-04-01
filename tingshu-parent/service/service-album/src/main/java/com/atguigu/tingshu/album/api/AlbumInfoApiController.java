package com.atguigu.tingshu.album.api;

import com.atguigu.tingshu.album.service.AlbumInfoService;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.common.util.AuthContextHolder;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.query.album.AlbumInfoQuery;
import com.atguigu.tingshu.vo.album.AlbumInfoVo;
import com.atguigu.tingshu.vo.album.AlbumListVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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

	@GetMapping("getAlbumInfo/{albumId}")
	public Result<AlbumInfo> getAlbumInfo(@PathVariable Long albumId){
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

}

