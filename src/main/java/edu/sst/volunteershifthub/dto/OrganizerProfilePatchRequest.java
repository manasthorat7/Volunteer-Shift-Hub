package edu.sst.volunteershifthub.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import jakarta.validation.constraints.NotBlank;

/** Omitted fields are preserved. Null clears mission; null for other fields is rejected. */
public class OrganizerProfilePatchRequest {
    @Pattern(regexp = "(?s).*\\P{javaWhitespace}.*") @Size(max = 255)
    private String organizationName;
    @Email @Pattern(regexp = "(?s).*\\P{javaWhitespace}.*") @Size(max = 255)
    private String email;
    @Size(max = 1000)
    private String mission;
    private List<@NotBlank @Size(max = 255) String> causes;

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
    @JsonSetter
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
