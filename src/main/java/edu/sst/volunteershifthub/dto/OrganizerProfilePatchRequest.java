package edu.sst.volunteershifthub.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Omitted fields are preserved. Explicit null is rejected for every field. Empty causes [] clears tags. */
public class OrganizerProfilePatchRequest {
    @TrimmedSize(min = 2, max = 100)
    private String organizationName;
    @Email @Pattern(regexp = "(?s).*\\P{javaWhitespace}.*") @Size(max = 254)
    private String email;
    @TrimmedSize(min = 5, max = 1000)
    private String mission;
    @Size(max = 10)
    private List<@NotBlank @TrimmedSize(min = 1, max = 40) String> causes;

    private boolean organizationNamePresent;
    private boolean emailPresent;
    private boolean missionPresent;
    private boolean causesPresent;

    public String getOrganizationName() { return organizationName; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setOrganizationName(String value) {
        organizationName = value;
        organizationNamePresent = true;
    }

    public String getEmail() { return email; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setEmail(String value) {
        email = value;
        emailPresent = true;
    }

    public String getMission() { return mission; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setMission(String value) {
        mission = value;
        missionPresent = true;
    }

    public List<String> getCauses() { return causes; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setCauses(List<String> value) {
        causes = value;
        causesPresent = true;
    }

    public boolean hasOrganizationName() { return organizationNamePresent; }
    public boolean hasEmail() { return emailPresent; }
    public boolean hasMission() { return missionPresent; }
    public boolean hasCauses() { return causesPresent; }
}
