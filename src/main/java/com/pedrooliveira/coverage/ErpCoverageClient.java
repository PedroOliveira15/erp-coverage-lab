package com.pedrooliveira.coverage;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class ErpCoverageClient {

    private final RestClient client;

    ErpCoverageClient(
            @Value("${erp.base-url}") String baseUrl,
            @Value("${erp.timeout}") Duration timeout
    ) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(timeout);
        requests.setReadTimeout(timeout);
        client = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
    }

    boolean covers(String postalCode, int number) {
        CoverageResponse result = client.get()
                .uri(url -> url.path("/coverage")
                        .queryParam("postalCode", postalCode)
                        .queryParam("number", number)
                        .build())
                .retrieve()
                .body(CoverageResponse.class);

        if (result == null || result.covered() == null) {
            throw new RestClientException("ERP returned no coverage decision");
        }
        return result.covered();
    }

    private record CoverageResponse(Boolean covered) {
    }
}
