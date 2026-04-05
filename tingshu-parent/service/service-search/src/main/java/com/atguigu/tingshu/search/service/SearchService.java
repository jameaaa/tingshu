package com.atguigu.tingshu.search.service;

import com.atguigu.tingshu.query.search.AlbumIndexQuery;
import com.atguigu.tingshu.vo.search.AlbumInfoIndexVo;
import com.atguigu.tingshu.vo.search.AlbumSearchResponseVo;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public interface SearchService {


    void upperAlbum(Long albumId);

    void lowerAlbum(Long albumId);

    AlbumSearchResponseVo search(AlbumIndexQuery albumIndexQuery) throws IOException;

    List<Map<String, Object>> channel(Long category1Id) throws Exception;

    List<String> completeSuggest(String keyword) throws IOException;

    void updateLatelyAlbumRanking() throws IOException;

    List<AlbumInfoIndexVo> findRankingList(Long category1Id, String dimension);
}
