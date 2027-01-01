package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.config.RequestJsonConfiguration;
import edu.sst.volunteershifthub.controller.OrganizerProfileController;
import edu.sst.volunteershifthub.controller.VolunteerShiftController;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.exception.*;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import edu.sst.volunteershifthub.service.VolunteerShiftService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {
    private OrganizerProfileService profiles;
    private VolunteerShiftService shifts;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        profiles = mock(OrganizerProfileService.class);
        shifts = mock(VolunteerShiftService.class);
        var builder = JsonMapper.builder();
        new RequestJsonConfiguration().customize(builder);
        mvc = MockMvcBuilders.standaloneSetup(new OrganizerProfileController(profiles),
                        new VolunteerShiftController(shifts))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(builder.build())).build();
    }

    private void error(ResultActions result, int status, String path, String message) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.errors").isMap());
        if (status >= 404) result.andExpect(jsonPath("$.errors").isEmpty());
    }

    @Test
    void mapsBusinessExceptions() throws Exception {
        when(profiles.findById(99L)).thenThrow(new OrganizerProfileNotFoundException("private detail"));
        when(shifts.findById(99L)).thenThrow(new VolunteerShiftNotFoundException("private detail"));
        when(shifts.findByOwnerId(99L, 0, 10)).thenThrow(new OrganizerProfileNotFoundException("private detail"));
        when(profiles.findAll(2, 10)).thenThrow(new InvalidRequestException("private detail"));
        when(profiles.patch(eq(1L), any())).thenThrow(new DuplicateOrganizerProfileEmailException("private detail"));
        error(mvc.perform(get("/api/profiles/99?unused=yes")), 404, "/api/profiles/99", "Organizer profile not found");
        error(mvc.perform(get("/api/listings/99")), 404, "/api/listings/99", "Volunteer shift not found");
        error(mvc.perform(get("/api/listings/by-owner/99")), 404, "/api/listings/by-owner/99", "Organizer profile not found");
        error(mvc.perform(get("/api/profiles").param("page", "2")), 400, "/api/profiles", "Invalid request");
        var result = mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON).content("{}"));
        error(result, 409, "/api/profiles/1", "Email already exists");
        result.andExpect(jsonPath("$.errors").isEmpty());
    }

    @Test
    void bodyValidationIncludesNestedFieldsAndMultipleErrors() throws Exception {
        var result = mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content("""
                {"organizationName":" ","email":"bad","mission":"x","causes":["",null]}
                """));
        error(result, 400, "/api/profiles", "Request body validation failed");
        result.andExpect(jsonPath("$.errors.organizationName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.mission").exists())
                .andExpect(jsonPath("$.errors['causes[0]']").exists())
                .andExpect(jsonPath("$.errors['causes[1]']").exists());
        verifyNoInteractions(profiles);
    }

    @Test
    void invalidPutAndPatchAreStructured() throws Exception {
        var put = mvc.perform(put("/api/listings/1").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"x","description":"x","causeTags":[""],"ownerId":0}
                """));
        error(put, 400, "/api/listings/1", "Request body validation failed");
        put.andExpect(jsonPath("$.errors.title").exists()).andExpect(jsonPath("$.errors.ownerId").exists())
                .andExpect(jsonPath("$.errors['causeTags[0]']").exists());
        var patch = mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"bad\"}"));
        error(patch, 400, "/api/profiles/1", "Request body validation failed");
        patch.andExpect(jsonPath("$.errors.email").exists());
        verifyNoInteractions(shifts);
    }

    @Test
    void parameterValidationNamesArePreserved() throws Exception {
        for (String id : List.of("0", "-1")) {
            var result = mvc.perform(get("/api/profiles/" + id));
            error(result, 400, "/api/profiles/" + id, "Request parameter validation failed");
            result.andExpect(jsonPath("$.errors.id").exists());
        }
        var page = mvc.perform(get("/api/listings").param("page", "-1").param("size", "101"));
        error(page, 400, "/api/listings", "Request parameter validation failed");
        page.andExpect(jsonPath("$.errors.page").exists()).andExpect(jsonPath("$.errors.size").exists());
        var owner = mvc.perform(get("/api/listings/by-owner/0"));
        error(owner, 400, "/api/listings/by-owner/0", "Request parameter validation failed");
        owner.andExpect(jsonPath("$.errors.ownerId").exists());
        for (String tag : List.of(" ", "x".repeat(41))) {
            var result = mvc.perform(get("/api/profiles/search").param("tag", tag));
            error(result, 400, "/api/profiles/search", "Request parameter validation failed");
            result.andExpect(jsonPath("$.errors.tag").exists());
        }
    }

    @Test
    void malformedParametersAndBodiesHaveSafeDetails() throws Exception {
        var id = mvc.perform(get("/api/profiles/abc"));
        error(id, 400, "/api/profiles/abc", "Invalid request");
        id.andExpect(jsonPath("$.errors.id").exists());
        var size = mvc.perform(get("/api/listings").param("size", "abc"));
        error(size, 400, "/api/listings", "Invalid request");
        size.andExpect(jsonPath("$.errors.size").exists());
        var missing = mvc.perform(get("/api/profiles/search"));
        error(missing, 400, "/api/profiles/search", "Invalid request");
        missing.andExpect(jsonPath("$.errors.tag").exists());
        for (String body : List.of("{bad", "", "{\"ownerId\":1.5}", "{\"title\":123}", "{\"title\":null}")) {
            var result = mvc.perform(patch("/api/listings/1").contentType(MediaType.APPLICATION_JSON).content(body));
            error(result, 400, "/api/listings/1", "Invalid request");
            if (body.contains("ownerId")) result.andExpect(jsonPath("$.errors.ownerId").exists());
            if (body.contains("title")) result.andExpect(jsonPath("$.errors.title").exists());
        }
        verifyNoInteractions(shifts);
    }

    @Test
    void frameworkStatusesAndHeadersArePreserved() throws Exception {
        var method = mvc.perform(delete("/api/profiles"));
        error(method, 405, "/api/profiles", "Method Not Allowed");
        method.andExpect(header().exists("Allow"));
        mvc.perform(delete("/api/profiles").accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isMethodNotAllowed()).andExpect(header().exists("Allow"));
        var type = mvc.perform(post("/api/profiles").contentType(MediaType.TEXT_PLAIN).content("text"));
        error(type, 415, "/api/profiles", "Unsupported Media Type");
        var missing = mvc.perform(get("/unknown-route"));
        error(missing, 404, "/unknown-route", "Not Found");
        when(profiles.findById(1L)).thenReturn(new OrganizerProfileResponse(1L, "River",
                "river@example.test", "Valid mission", List.of()));
        mvc.perform(get("/api/profiles/1").accept(MediaType.TEXT_PLAIN)).andExpect(status().isNotAcceptable());
    }

    @Test
    void explicitNullsAndMissingBodiesAreRejected() throws Exception {
        for (String field : List.of("organizationName", "email", "mission", "causes")) {
            var result = mvc.perform(patch("/api/profiles/1").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"" + field + "\":null}"));
            error(result, 400, "/api/profiles/1", "Invalid request");
            result.andExpect(jsonPath("$.errors." + field).exists());
        }
        for (String field : List.of("title", "description", "causeTags", "ownerId")) {
            var result = mvc.perform(patch("/api/listings/1").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"" + field + "\":null}"));
            error(result, 400, "/api/listings/1", "Invalid request");
            result.andExpect(jsonPath("$.errors." + field).exists());
        }
        error(mvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON)),
                400, "/api/profiles", "Invalid request");
        verifyNoInteractions(profiles, shifts);
    }

    @Test
    void oversizedArraysAndInvalidOwnerHaveFieldDetails() throws Exception {
        String tags = String.join(",", java.util.Collections.nCopies(11, "\"tag\""));
        var oversized = mvc.perform(patch("/api/listings/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"causeTags\":[" + tags + "]}"));
        error(oversized, 400, "/api/listings/1", "Request body validation failed");
        oversized.andExpect(jsonPath("$.errors.causeTags").exists());
        var owner = mvc.perform(patch("/api/listings/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ownerId\":0}"));
        error(owner, 400, "/api/listings/1", "Request body validation failed");
        owner.andExpect(jsonPath("$.errors.ownerId").exists());
    }

    @Test
    void unexpectedFailureIsSafe() throws Exception {
        when(profiles.findById(1L)).thenThrow(new RuntimeException("sensitive SQL credential detail"));
        var result = mvc.perform(get("/api/profiles/1"));
        error(result, 500, "/api/profiles/1", "Internal server error");
        result.andExpect(jsonPath("$.errors").isEmpty());
        assertFalse(result.andReturn().getResponse().getContentAsString().contains("sensitive"));
    }

    @Test
    void constraintViolationHandlerUsesPropertyName() {
        record Parameters(@jakarta.validation.constraints.Min(0) int page) {}
        try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(new Parameters(-1));
            var response = new GlobalExceptionHandler().handleParameterValidation(
                    new jakarta.validation.ConstraintViolationException(violations),
                    new org.springframework.mock.web.MockHttpServletRequest("GET", "/test"));
            assertEquals(400, response.getStatusCode().value());
            assertTrue(response.getBody().errors().containsKey("page"));
        }
    }

}
