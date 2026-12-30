package com.buildconnect;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.security.SecureRandom;
import java.security.MessageDigest;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

@Service
@Profile("demo")
class DemoStore implements Store {
    private record Account(User user, byte[] salt, byte[] hash) {}
    private final Map<String,Account> accounts=new ConcurrentHashMap<>();
    private final Map<String,Contractor> profiles=new ConcurrentHashMap<>();
    private final SecureRandom random=new SecureRandom();
    private static byte[] hash(String password,byte[] salt) throws Exception {
        PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,120_000,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }
    public User register(Registration input) throws Exception {
        Registration r=Validation.registration(input);
        User user=new User(UUID.randomUUID().toString(),r.fullname(),r.email(),r.phone(),r.city(),r.role());
        byte[] salt=new byte[16]; random.nextBytes(salt);
        if(accounts.putIfAbsent(r.email(),new Account(user,salt,hash(r.password(),salt)))!=null)
            throw new UserError("This email is already registered.");
        return user;
    }
    public User login(String email,String password) throws Exception {
        Account a=accounts.get(Validation.key(email));
        if(a==null||password==null||password.length()>128||!MessageDigest.isEqual(a.hash(),hash(password,a.salt())))
            throw new UserError("Incorrect email or password.");
        return a.user();
    }
    public Contractor profile(String uid) { return profiles.get(uid); }
    public void saveProfile(User u,ProfileInput p) {
        if (!"contractor".equals(u.role())) throw new UserError("Only contractors can publish a profile.");
        profiles.put(u.uid(),new Contractor(u.uid(),u.fullname(),u.phone(),u.city(),p.service(),p.experience(),p.description(),p.availability()));
    }
    public List<Contractor> search(String city,String service) {
        return profiles.values().stream().filter(Contractor::availability)
                .filter(c->city.isBlank()||Validation.key(city).equals(Validation.key(c.city())))
                .filter(c->service.isBlank()||service.equalsIgnoreCase(c.service()))
                .sorted(Comparator.comparing(Contractor::fullname)).toList();
    }
    public void check() {}
}
