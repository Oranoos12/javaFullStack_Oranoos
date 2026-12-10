package be.pxl.configservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ConfigServiceApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void servesPortOfEveryService() throws Exception {
        expectPort("recipe-service", "8081");
        expectPort("order-service", "8082");
        expectPort("inventory-service", "8083");
        expectPort("delivery-service", "8084");
        expectPort("notification-service", "8085");
        expectPort("discovery-service", "8061");
    }

    private void expectPort(String service, String port) throws Exception {
        mockMvc.perform(get("/" + service + "/default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(service))
                .andExpect(jsonPath("$.propertySources[*].source['server.port']", hasItem(port)));
    }

    @Test
    void sharedApplicationPropertiesReachEveryService() throws Exception {
        mockMvc.perform(get("/order-service/default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propertySources[*].source['eureka.client.serviceUrl.defaultZone']",
                        hasItem("${EUREKA_URL:http://localhost:8061/eureka/}")));
    }

    @Test
    void orderServiceGetsFeignTimeoutsAndCircuitBreaker() throws Exception {
        mockMvc.perform(get("/order-service/default"))
                .andExpect(jsonPath("$.propertySources[*].source['spring.cloud.openfeign.circuitbreaker.enabled']", hasItem("true")))
                .andExpect(jsonPath("$.propertySources[*].source['spring.cloud.openfeign.client.config.default.read-timeout']", hasItem("3000")));
    }

    @Test
    void gatewayRoutesUseServiceNamesViaLoadBalancer() throws Exception {
        mockMvc.perform(get("/gateway-service/default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propertySources[*].source['server.port']", hasItem(8080)))
                .andExpect(jsonPath("$.propertySources[*].source['spring.cloud.gateway.server.webflux.routes[0].uri']",
                        hasItem("lb://recipe-service")))
                .andExpect(jsonPath("$.propertySources[*].source['spring.cloud.gateway.server.webflux.routes[1].uri']",
                        hasItem("lb://order-service")))
                .andExpect(jsonPath("$.propertySources[*].source['spring.cloud.gateway.server.webflux.routes[2].uri']",
                        hasItem("lb://inventory-service")))
                .andExpect(jsonPath("$.propertySources[*].source['spring.cloud.gateway.server.webflux.routes[3].uri']",
                        hasItem("lb://delivery-service")));
    }

    @Test
    void gatewayAllowsCorsForAngularFrontend() throws Exception {
        mockMvc.perform(get("/gateway-service/default"))
                .andExpect(jsonPath("$.propertySources[*].source['spring.cloud.gateway.server.webflux.globalcors.corsConfigurations[/**].allowedOrigins']",
                        hasItem("http://localhost:4200")));
    }
}
