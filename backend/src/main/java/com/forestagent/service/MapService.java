package com.forestagent.service;

import com.forestagent.client.KakaoLocalClient;
import com.forestagent.dto.MapSearchDto;
import com.forestagent.utils.RequestValues;
import org.springframework.stereotype.Service;

@Service
public class MapService {
    private final KakaoLocalClient client;
    public MapService(KakaoLocalClient client) { this.client = client; }
    public MapSearchDto search(String query) { return client.search(RequestValues.query(query, true)); }
}
