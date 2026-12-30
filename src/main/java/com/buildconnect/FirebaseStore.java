package com.buildconnect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.UserRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Service
@Profile("!demo")
class FirebaseStore implements Store {
    private final Firestore db;
    private final FirebaseAuth auth;
    private final ObjectMapper json;
    private final String apiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    FirebaseStore(Firestore db, FirebaseApp app, ObjectMapper json,
                  @Value("${firebase.web-api-key}") String apiKey) {
        this.db=db; this.auth=FirebaseAuth.getInstance(app); this.json=json; this.apiKey=apiKey.trim();
    }

    public User register(Registration input) throws Exception {
        Registration r=Validation.registration(input);
        UserRecord account;
        try {
            account=auth.createUser(new UserRecord.CreateRequest().setEmail(r.email())
                    .setPassword(r.password()).setDisplayName(r.fullname()));
        } catch (FirebaseAuthException e) {
            if ("EMAIL_ALREADY_EXISTS".equals(String.valueOf(e.getAuthErrorCode())))
                throw new UserError("This email is already registered. Please log in.");
            throw e;
        }
        User user=new User(account.getUid(),r.fullname(),r.email(),r.phone(),r.city(),r.role());
        Map<String,Object> data=new HashMap<>();
        data.put("fullname",user.fullname()); data.put("email",user.email());
        data.put("phone",user.phone()); data.put("city",user.city()); data.put("role",user.role());
        data.put("createdAt",FieldValue.serverTimestamp());
        try {
            db.collection("users").document(user.uid()).set(data).get();
        } catch (Exception e) {
            try { auth.deleteUser(user.uid()); } catch (Exception cleanup) { e.addSuppressed(cleanup); }
            throw e;
        }
        return user;
    }

    public User login(String email,String password) throws Exception {
        if (apiKey.isBlank()) throw new UserError("Firebase Web API key is not configured. Restart using START-BUILDCONNECT.bat.");
        if (Validation.text(email).isBlank() || password==null || password.isBlank() || password.length()>128)
            throw new UserError("Enter your email and password.");
        String payload=json.writeValueAsString(Map.of("email",Validation.key(email),"password",password,"returnSecureToken",true));
        HttpRequest req=HttpRequest.newBuilder(URI.create("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="+URLEncoder.encode(apiKey,StandardCharsets.UTF_8)))
                .timeout(Duration.ofSeconds(25)).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
        HttpResponse<String> response=http.send(req,HttpResponse.BodyHandlers.ofString());
        JsonNode body=json.readTree(response.body());
        if (response.statusCode()!=200) {
            String code=body.path("error").path("message").asText();
            if (code.contains("API_KEY") || code.contains("OPERATION_NOT_ALLOWED") || code.contains("PROJECT_NOT_FOUND"))
                throw new UserError("Firebase login configuration is incorrect. Check your Web API key and Email/Password provider.");
            if (response.statusCode()==429 || code.contains("TOO_MANY_ATTEMPTS")) throw new UserError("Too many attempts. Please try again later.");
            if (response.statusCode()>=500) throw new UserError("Firebase login is temporarily unavailable.");
            throw new UserError("Incorrect email or password.");
        }
        String uid=auth.verifyIdToken(body.path("idToken").asText()).getUid();
        DocumentSnapshot doc=db.collection("users").document(uid).get().get();
        if (!doc.exists()) throw new UserError("Your BuildConnect profile is missing. Contact the project administrator.");
        String role=field(doc,"role");
        if (!List.of("owner","contractor").contains(role)) throw new UserError("Invalid account type.");
        return new User(uid,name(doc),field(doc,"email"),field(doc,"phone"),field(doc,"city"),role);
    }

    public Contractor profile(String uid) throws Exception {
        DocumentSnapshot doc=db.collection("contractors").document(uid).get().get();
        return doc.exists()? contractor(doc):null;
    }
    public void saveProfile(User user,ProfileInput input) throws Exception {
        if (!"contractor".equals(user.role())) throw new UserError("Only contractors can publish a profile.");
        Map<String,Object> data=new HashMap<>();
        data.put("fullname",user.fullname()); data.put("phone",user.phone()); data.put("city",user.city());
        data.put("cityKey",Validation.key(user.city())); data.put("service",input.service()); data.put("experience",input.experience());
        data.put("description",input.description()); data.put("availability",input.availability()); data.put("updatedAt",FieldValue.serverTimestamp());
        db.collection("contractors").document(user.uid()).set(data).get();
    }
    public List<Contractor> search(String city,String service) throws Exception {
        // Single-field query avoids requiring a custom composite index for this student MVP.
        Query query=db.collection("contractors").whereEqualTo("availability",true);
        List<Contractor> result=new ArrayList<>();
        for (DocumentSnapshot doc:query.get().get().getDocuments()) {
            Contractor c=contractor(doc);
            if ((!city.isBlank() && !Validation.key(city).equals(Validation.key(c.city()))) ||
                    (!service.isBlank() && !service.equalsIgnoreCase(c.service()))) continue;
            result.add(c);
        }
        result.sort(Comparator.comparing(Contractor::fullname,String.CASE_INSENSITIVE_ORDER));
        return result;
    }
    public void check() throws Exception { db.collection("users").limit(1).get().get(); }
    private static String field(DocumentSnapshot d,String key) {
        String s=d.getString(key); return s==null?"":s;
    }
    private static String name(DocumentSnapshot d) {
        String name=field(d,"fullname"); return name.isBlank()?field(d,"fullName"):name;
    }
    private static Contractor contractor(DocumentSnapshot d) {
        Long years=d.getLong("experience");
        return new Contractor(d.getId(),name(d),field(d,"phone"),field(d,"city"),field(d,"service"),
                years==null?0:years.intValue(),field(d,"description"),Boolean.TRUE.equals(d.getBoolean("availability")));
    }
}
