package com.atguigu.tingshu.album.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.atguigu.tingshu.album.mapper.*;
import com.atguigu.tingshu.album.service.BaseCategoryService;
import com.atguigu.tingshu.model.album.*;
import com.atguigu.tingshu.vo.search.AlbumInfoIndexVo;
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

	@Override
	public JSONObject getBaseCategoryListByCategory1Id(Long category1Id) {
		//1 根据一级分类id查询一级分类数据
		// 把一级分类数据封装到JSONObject
		BaseCategory1 baseCategory1 = baseCategory1Mapper.selectById(category1Id);
		JSONObject category1 = new JSONObject();
		category1.put("categoryId", category1Id);
		category1.put("categoryName", baseCategory1.getName());

		//2 根据一级分类id查询下面所有二级和三级数据，查询视图实现
		LambdaQueryWrapper<BaseCategoryView> wrapper = new LambdaQueryWrapper<>();
		wrapper.eq(BaseCategoryView::getCategory1Id, category1Id);
		List<BaseCategoryView> baseCategoryViewList = baseCategoryViewMapper.selectList(wrapper);

		//3 把第二步查询数据，根据二级分类id进行分组，返回map集合
		// map的key是二级分类id，map的value是每组数据
		Map<Long, List<BaseCategoryView>> map =
				baseCategoryViewList.stream().collect(
						Collectors.groupingBy(BaseCategoryView::getCategory2Id)
				);

		//4 遍历map集合，封装二级分类数据，最终把二级集合放到一级分类里面
		// 创建集合封装多个二级分类
		List<JSONObject> category2Child = new ArrayList<>();
		map.forEach((k, v) -> {
			Long categoryId2 = k;
			List<BaseCategoryView> baseCategoryViewList2 = v;

			//封装二级分类数据
			JSONObject category2 = new JSONObject();
			category2.put("categoryId", categoryId2);
			category2.put("categoryName", baseCategoryViewList2.get(0).getCategory2Name());

			//5 封装三级，把三级放到二级分类里面
			// List<BaseCategoryView> -- List<JSONObject>
			List<JSONObject> category3Child = new ArrayList<>();
			baseCategoryViewList2.stream().forEach(category3View -> {
				JSONObject category3 = new JSONObject();
				category3.put("categoryId", category3View.getCategory3Id());
				category3.put("categoryName", category3View.getCategory3Name());
				category3Child.add(category3);
			});

			//把三级数据集合放到二级里面
			category2.put("categoryChild", category3Child);

			//多个二级分类放到集合里面
			category2Child.add(category2);
		});

			//把二级数据list集合放到一级分类里面
		category1.put("categoryChild", category2Child);

		return category1;
	}

	@Override
	public List<BaseCategory1> findAllCategory1() {
		List<BaseCategory1> category1List = baseCategory1Mapper.selectList(null);
		return category1List;
	}

}
