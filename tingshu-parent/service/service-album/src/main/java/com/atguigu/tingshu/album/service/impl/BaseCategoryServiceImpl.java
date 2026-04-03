package com.atguigu.tingshu.album.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.atguigu.tingshu.album.mapper.*;
import com.atguigu.tingshu.album.service.BaseCategoryService;
import com.atguigu.tingshu.model.album.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@SuppressWarnings({"all"})
public class BaseCategoryServiceImpl extends ServiceImpl<BaseCategory1Mapper, BaseCategory1> implements BaseCategoryService {

	@Autowired
	private BaseCategory1Mapper baseCategory1Mapper;

	@Autowired
	private BaseCategory2Mapper baseCategory2Mapper;

	@Autowired
	private BaseCategory3Mapper baseCategory3Mapper;
	
	@Autowired
	private BaseCategoryViewMapper baseCategoryViewMapper;

	@Autowired
	private BaseAttributeMapper baseAttributeMapper;

	//查询所有分类
	@Override
	public List<JSONObject> getBaseCategoryList() {
		List<BaseCategoryView> baseCategoryViewList = baseCategoryViewMapper.selectList(null);

		List<JSONObject> finallist = new ArrayList<>();

		Map<Long, List<BaseCategoryView>> map = baseCategoryViewList.stream()
				.collect(Collectors.groupingBy(BaseCategoryView::getCategory1Id));

		map.forEach((K,V)->{
					Long category1Id=K;
					List<BaseCategoryView> baseCategoryViewList1=V;

					JSONObject jsonObject1 = new JSONObject();
					jsonObject1.put("categoryId",category1Id);
					jsonObject1.put("categoryName",baseCategoryViewList1.get(0).getCategory1Name());


					Map<Long, List<BaseCategoryView>> map2 = baseCategoryViewList1.stream()
							.collect(Collectors.groupingBy(BaseCategoryView::getCategory2Id));

					List<JSONObject> categoryChild2 = new ArrayList<>();
					map2.forEach((k1,v1)->{
						Long category2Id=k1;
						List<BaseCategoryView> baseCategoryViewList2=v1;
						JSONObject jsonObject2 = new JSONObject();
						jsonObject2.put("categoryId",category2Id);
						jsonObject2.put("categoryName",baseCategoryViewList2.get(0).getCategory2Name());


						List<JSONObject> categoryChild3 = baseCategoryViewList2.stream().map(BaseCategoryView -> {
									JSONObject jsonObject3 = new JSONObject();
									jsonObject3.put("categoryId", BaseCategoryView.getCategory3Id());
									jsonObject3.put("categoryName", BaseCategoryView.getCategory3Name());
									return jsonObject3;
								}
						).collect(Collectors.toList());
						jsonObject2.put("categoryChild",categoryChild3);
						categoryChild2.add(jsonObject2);

					});
					jsonObject1.put("categoryChild",categoryChild2);
					finallist.add(jsonObject1);
				}
				);
		return finallist;
	}

	@Override
	public List<BaseAttribute> findAttribute(Long category1Id) {
		return baseAttributeMapper.selectAttribute(category1Id);
	}

//	根据三级id获取一级二级id
	@Override
	public BaseCategoryView getCategoryView(Long category3Id) {
		BaseCategoryView baseCategoryView = baseCategoryViewMapper.selectById(category3Id);
		return baseCategoryView;
	}

	@Override
	public List<BaseCategory3> selectTopBaseCategory3(Long category1Id) {
		LambdaQueryWrapper<BaseCategory2> wrapper2 = new LambdaQueryWrapper<>();
		wrapper2.eq(BaseCategory2::getCategory1Id, category1Id);  // 条件：category1Id 等于传入值
		List<BaseCategory2> baseCategory2List = baseCategory2Mapper.selectList(wrapper2);  // 执行查询，返回列表

		List<Long> collect = baseCategory2List.stream().map(BaseCategory2::getId)
				.collect(Collectors.toList());

		LambdaQueryWrapper<BaseCategory3> wrapper3 = new LambdaQueryWrapper<>();
		wrapper3.in(BaseCategory3::getCategory2Id,collect);
		wrapper3.eq(BaseCategory3::getIsTop,1);
		wrapper3.last(" limit 7");                                     // SQL 尾部追加限制：最多 7 条
		List<BaseCategory3> baseCategory3List = baseCategory3Mapper.selectList(wrapper3); // 查询
		return baseCategory3List;                                       // 返回结果


	}
}
