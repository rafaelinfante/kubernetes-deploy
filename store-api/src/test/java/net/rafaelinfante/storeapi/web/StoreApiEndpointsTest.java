package net.rafaelinfante.storeapi.web;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class StoreApiEndpointsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheCatalog() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].sku", is("DSK-114")));
    }

    @Test
    void findsOneProductCaseInsensitively() throws Exception {
        mvc.perform(get("/api/products/dsk-114"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Standing Desk")));
    }

    @Test
    void returns404ForUnknownSku() throws Exception {
        mvc.perform(get("/api/products/NOPE"))
                .andExpect(status().isNotFound());
    }

    @Test
    void infoReportsTheRunningInstance() throws Exception {
        mvc.perform(get("/api/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app", is("store-api")))
                .andExpect(jsonPath("$.instance").exists())
                .andExpect(jsonPath("$.secretConfigured", is(false)));
    }

    @Test
    void loadEndpointBurnsForTheRequestedWindow() throws Exception {
        mvc.perform(get("/api/load").param("millis", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iterations", is(greaterThan(0))))
                .andExpect(jsonPath("$.requestedMillis", is(5)))
                .andExpect(jsonPath("$.appliedMillis", is(5)));
    }

    @Test
    void readinessCanBeToggled() throws Exception {
        mvc.perform(post("/api/admin/readiness/down"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readiness", is("REFUSING_TRAFFIC")));
        mvc.perform(post("/api/admin/readiness/up"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readiness", is("ACCEPTING_TRAFFIC")));
    }

    @Test
    void rejectsUnknownReadinessState() throws Exception {
        mvc.perform(post("/api/admin/readiness/sideways"))
                .andExpect(status().isBadRequest());
    }
}
