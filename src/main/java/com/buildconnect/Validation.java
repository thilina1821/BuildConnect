package com.buildconnect;

import java.util.List;
import java.util.Locale;

final class Validation {
    static final List<String> SERVICES = List.of("Mason", "Building Contractor", "Painter", "Plumber", "Electrician", "Carpenter", "Tiler");
    static final List<String> CITIES = List.of("Colombo","Gampaha","Negombo","Kandy","Vavuniya","Kurunegala","Galle","Jaffna","Anuradhapura","Matara","Ratnapura","Badulla","Trincomalee","Batticaloa","Kalutara","Hambantota","Puttalam","Other");
    static String text(String value) { return value == null ? "" : value.trim(); }
    static String key(String value) { return text(value).toLowerCase(Locale.ROOT); }
    static String required(String value, int max, String label) {
        String t = text(value);
        if (t.isEmpty() || t.length() > max) throw new UserError(label + " is required (maximum " + max + " characters).");
        return t;
    }
    static Registration registration(Registration r) {
        String name = required(r.fullname(), 100, "Full name");
        String email = key(required(r.email(), 150, "Email"));
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw new UserError("Enter a valid email address.");
        String phone = required(r.phone(), 20, "Phone");
        if (!phone.matches("[+0-9() -]{7,20}") || phone.replaceAll("\\D","").length() < 7) throw new UserError("Enter a valid phone number.");
        String city = required(r.city(), 100, "City");
        if (r.password() == null || r.password().length() < 8 || r.password().length() > 128) throw new UserError("Password must have 8–128 characters.");
        if (!r.password().equals(r.confirmPassword())) throw new UserError("Passwords do not match.");
        if (!List.of("owner","contractor").contains(text(r.role()))) throw new UserError("Select an account type.");
        return new Registration(name,email,phone,city,r.password(),r.confirmPassword(),r.role());
    }
    static ProfileInput profile(String service, String years, String description, boolean available) {
        if (!SERVICES.contains(service)) throw new UserError("Select a valid service.");
        int exp;
        try { exp = Integer.parseInt(years); } catch (Exception e) { throw new UserError("Enter a valid number of years."); }
        if (exp < 0 || exp > 70) throw new UserError("Experience must be between 0 and 70 years.");
        return new ProfileInput(service,exp,required(description,1000,"Description"),available);
    }
}
