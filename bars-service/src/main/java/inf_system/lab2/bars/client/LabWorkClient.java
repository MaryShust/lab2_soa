package inf_system.lab2.bars.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import inf_system.lab2.bars.model.LabWork;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Optional;

@Component
public class LabWorkClient {

    private final RestTemplate restTemplate;
    private final String serviceId;
    private final ObjectMapper mapper = new ObjectMapper();

    public LabWorkClient(RestTemplate loadBalancedRestTemplate,
                         @Value("${bars.upstream.service-id:labwork-service}") String serviceId) {
        this.restTemplate = loadBalancedRestTemplate;
        this.serviceId = serviceId;
    }

    public Optional<LabWork> getById(Long id) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl())
                .path("/labworks/{id}")
                .buildAndExpand(id)
                .toUri();
        try {
            LabWork body = restTemplate.getForObject(uri, LabWork.class);
            return Optional.ofNullable(body);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new BadUpstreamRequestException(extractMessage(ex));
            }
            throw new UpstreamFailureException(ex.getStatusCode().value(), extractMessage(ex));
        } catch (HttpServerErrorException ex) {
            throw new UpstreamFailureException(ex.getStatusCode().value(), extractMessage(ex));
        } catch (Exception ex) {
            throw new UpstreamFailureException(502, "Сбой вызова первого сервиса: " + ex.getMessage());
        }
    }

    public LabWork update(LabWork labWork) {
        String query = new LabWorkQueryBuilder().build(labWork);
        URI uri = URI.create(baseUrl() + "/labworks/" + labWork.getId() + "?" + query);
        try {
            return restTemplate.exchange(uri, HttpMethod.PUT, new HttpEntity<>(new HttpHeaders()), LabWork.class)
                    .getBody();
        } catch (HttpClientErrorException.NotFound ex) {
            throw new NotFoundUpstreamException(extractMessage(ex));
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new BadUpstreamRequestException(extractMessage(ex));
            }
            throw new UpstreamFailureException(ex.getStatusCode().value(), extractMessage(ex));
        } catch (HttpServerErrorException ex) {
            throw new UpstreamFailureException(ex.getStatusCode().value(), extractMessage(ex));
        } catch (Exception ex) {
            throw new UpstreamFailureException(502, "Сбой вызова первого сервиса: " + ex.getMessage());
        }
    }

    public long countByDifficulty(String difficulty) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl())
                .path("/labworks/by-difficulty")
                .queryParam("difficulty", difficulty)
                .build()
                .toUri();
        try {
            Long body = restTemplate.getForObject(uri, Long.class);
            return body == null ? 0L : body;
        } catch (HttpClientErrorException ex) {
            throw new UpstreamFailureException(ex.getStatusCode().value(), extractMessage(ex));
        } catch (HttpServerErrorException ex) {
            throw new UpstreamFailureException(ex.getStatusCode().value(), extractMessage(ex));
        } catch (Exception ex) {
            throw new UpstreamFailureException(502, "Сбой вызова первого сервиса: " + ex.getMessage());
        }
    }

    private String baseUrl() {
        return "http://" + serviceId;
    }

    private String extractMessage(HttpClientErrorException ex) {
        return extractMessage(ex.getResponseBodyAsString());
    }

    private String extractMessage(HttpServerErrorException ex) {
        return extractMessage(ex.getResponseBodyAsString());
    }

    private String extractMessage(String body) {
        if (body == null || body.isBlank()) {
            return "Ошибка первого сервиса";
        }
        try {
            return mapper.readTree(body).path("message").asText("Ошибка первого сервиса");
        } catch (Exception ex) {
            return "Ошибка первого сервиса";
        }
    }

    public static class UpstreamFailureException extends RuntimeException {
        private final int status;

        public UpstreamFailureException(int status, String message) {
            super(message);
            this.status = status;
        }

        public int getStatus() {
            return status;
        }
    }

    public static class BadUpstreamRequestException extends RuntimeException {
        public BadUpstreamRequestException(String message) {
            super(message);
        }
    }

    public static class NotFoundUpstreamException extends RuntimeException {
        public NotFoundUpstreamException(String message) {
            super(message);
        }
    }
}
