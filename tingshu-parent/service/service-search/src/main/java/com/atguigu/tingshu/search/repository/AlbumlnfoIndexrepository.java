package com.atguigu.tingshu.search.repository;

import com.atguigu.tingshu.model.search.AlbumInfoIndex;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface AlbumlnfoIndexrepository extends ElasticsearchRepository<AlbumInfoIndex,Long> {
}
