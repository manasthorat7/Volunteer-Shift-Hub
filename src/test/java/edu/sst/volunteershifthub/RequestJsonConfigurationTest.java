package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.config.RequestJsonConfiguration;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftCreateRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftPatchRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class RequestJsonConfigurationTest {
    private final JsonMapper mapper;

    RequestJsonConfigurationTest() {
        var builder = JsonMapper.builder();
        new RequestJsonConfiguration().customize(builder);
        mapper = builder.build();
    }

    @Test
    void rejectsScalarCoercionForRequestFields() {
        for (String json : new String[] {
                "{\"ownerId\":1.5}", "{\"ownerId\":\"1\"}", "{\"ownerId\":true}",
                "{\"title\":123}", "{\"description\":false}", "{\"causeTags\":[123]}"
        }) {
            assertThrows(JacksonException.class, () -> mapper.readValue(json, VolunteerShiftPatchRequest.class));
        }
        assertThrows(JacksonException.class, () -> mapper.readValue(
                "{\"organizationName\":123}", OrganizerProfilePatchRequest.class));
        assertThrows(JacksonException.class, () -> mapper.readValue(
                "{\"ownerId\":1.5}", VolunteerShiftCreateRequest.class));
    }

    @Test
    void acceptsCorrectTypesAndPreservesPatchPresence() {
        var patch = mapper.readValue("{\"ownerId\":12,\"title\":\"River shift\"}", VolunteerShiftPatchRequest.class);
        assertEquals(12L, patch.getOwnerId());
        assertTrue(patch.hasTitle());
        assertFalse(patch.hasDescription());
    }
}
