package com.n3.mebe.user.entity;

import com.n3.mebe.user.api.UserStatus;
import com.n3.mebe.user.api.UserRole;
import java.time.Instant;
import java.time.LocalDate;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.util.*;

@Entity
@Getter
@Setter
@Table(name = "[user]")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "[user_id]")
    int userId;

     String avatar;
    @Column(name = "first_name")
     String firstName;

    @Column(name = "last_name")
     String lastName;

     String username;
     String email;

     String password;

    @Column(name = "[birth_date]")
     LocalDate birthOfDate;

     @Convert(converter = UserRole.JpaConverter.class)
     UserRole role;

    @Column(name = "phone")
     String phoneNumber;

     int point;

    @Column(name = "[status]")
     @Convert(converter = UserStatus.JpaConverter.class)
     UserStatus status;

    @Column(name = "created_at")
     Instant createAt;

    @Column(name = "updated_at")
     Instant updateAt;

    @Column(name = "deleted_at")
     Instant deleteAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL)
    List<Address> listAddress = new ArrayList<>();
}
