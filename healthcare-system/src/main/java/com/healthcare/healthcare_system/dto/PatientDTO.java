package com.healthcare.healthcare_system.dto;

import com.healthcare.healthcare_system.entity.Patient;

public class PatientDTO {
    private Long id;
    private String name;
    private String phone;
    private Integer age;
    private String profilePicture;
    private String gender;
    private UserDTO user;

    public PatientDTO() {}

    public static PatientDTO fromEntity(Patient p) {
        if (p == null) return null;
        PatientDTO dto = new PatientDTO();
        dto.setId(p.getId());
        dto.setName(p.getName());
        dto.setPhone(p.getPhone());
        dto.setAge(p.getAge());
        dto.setProfilePicture(p.getProfilePicture());
        dto.setGender(p.getGender() != null ? p.getGender().name() : null);
        if (p.getUser() != null) {
            dto.setUser(new UserDTO(p.getUser()));
        }
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public String getProfilePicture() { return profilePicture; }
    public void setProfilePicture(String profilePicture) { this.profilePicture = profilePicture; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public UserDTO getUser() { return user; }
    public void setUser(UserDTO user) { this.user = user; }
}
