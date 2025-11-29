package org.spacelab.housingutilitiessystemuser.entity;

import lombok.Data;
import org.spacelab.housingutilitiessystemuser.entity.location.City;
import org.spacelab.housingutilitiessystemuser.entity.location.House;
import org.spacelab.housingutilitiessystemuser.entity.location.Street;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DocumentReference;

import java.time.Instant;

@Data
@Document
public class User {
    @Id
    private String id;

    private String firstName;
    private String middleName;
    private String lastName;
    private String phone;
    private String email;

    // Address fields (simplified for now, can be expanded later)
    @DocumentReference(lazy = true)
    private City city;
    @DocumentReference(lazy = true)
    private Street street;
    @DocumentReference(lazy = true)
    private House house;

    private String houseNumber;
    private String apartmentNumber;
    private Double apartmentArea;
    private String accountNumber;
    private String status; // Using String for now, can be Enum
    private String password;
    private String login;
    private String photo;
    private Role role = Role.USER;
    private boolean online;
    private Instant lastActiveAt;
    private boolean enabled = true; // Default to enabled

    public String getFullName() {
        return lastName + " " + firstName + " " + middleName;
    }
}
