package com.buildconnect;

import java.util.List;

record User(String uid, String fullname, String email, String phone, String city, String role) {}
record Registration(String fullname, String email, String phone, String city, String password, String confirmPassword, String role) {}
record Contractor(String uid, String fullname, String phone, String city, String service, int experience, String description, boolean availability) {}
record ProfileInput(String service, int experience, String description, boolean availability) {}

interface Store {
    User register(Registration registration) throws Exception;
    User login(String email, String password) throws Exception;
    Contractor profile(String uid) throws Exception;
    void saveProfile(User user, ProfileInput input) throws Exception;
    List<Contractor> search(String city, String service) throws Exception;
    void check() throws Exception;
}

class UserError extends RuntimeException {
    UserError(String message) { super(message); }
}
