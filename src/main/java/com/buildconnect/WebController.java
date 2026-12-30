package com.buildconnect;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
class WebController {
    private static final Logger LOG=LoggerFactory.getLogger(WebController.class);
    private final Store store;
    private final boolean demo;
    WebController(Store store, Environment env) {
        this.store=store; this.demo=Arrays.asList(env.getActiveProfiles()).contains("demo");
    }

    private User user(HttpSession s) { return (User)s.getAttribute("user"); }
    private String csrf(HttpSession s) {
        String token=(String)s.getAttribute("csrf");
        if(token==null) { token=UUID.randomUUID().toString(); s.setAttribute("csrf",token); }
        return token;
    }
    private boolean valid(HttpSession s,String token) { return token!=null && token.equals(s.getAttribute("csrf")); }
    private static String esc(Object value) { return Pages.escape(value); }
    private Map<String,String> context(HttpSession s, String title) {
        Map<String,String> v=new HashMap<>();
        v.put("TITLE",esc(title)); v.put("CSRF",csrf(s)); v.put("CITY_LIST",Pages.cityList());
        User u=user(s);
        String nav="<a href=\"/\">Home</a><a href=\"/contractors\">Find professionals</a>";
        if(u==null) nav+="<a href=\"/login\">Log in</a><a class=\"button small\" href=\"/register\">Join now</a>";
        else nav+="<a href=\"/dashboard\">Dashboard</a><form class=\"inline\" method=\"post\" action=\"/logout\"><input type=\"hidden\" name=\"csrf\" value=\""+csrf(s)+"\"><button class=\"nav-button\" type=\"submit\">Log out</button></form>";
        v.put("NAV",nav);
        v.put("DEMO",demo?"<div class=\"demo-banner\">DEMO MODE · Data is temporary and is not saved to Firebase.</div>":"");
        return v;
    }
    private ResponseEntity<String> page(HttpSession s,String template,String title,Map<String,String> vars,HttpStatus status) {
        Map<String,String> v=context(s,title); v.putAll(vars);
        v.put("CONTENT",Pages.render(template,v));
        return ResponseEntity.status(status).contentType(new MediaType("text","html",java.nio.charset.StandardCharsets.UTF_8))
                .header("Cache-Control","no-store").header("X-Content-Type-Options","nosniff")
                .header("Content-Security-Policy","default-src 'self'; style-src 'self'; img-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'")
                .body(Pages.render("layout",v));
    }
    private ResponseEntity<String> redirect(String target) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(target)).header("Cache-Control","no-store").build();
    }
    private ResponseEntity<String> forbidden(HttpSession s) {
        return page(s,"message","Request blocked",Map.of("MESSAGE","Please go back and submit the form again."),HttpStatus.FORBIDDEN);
    }
    private String error(Exception e) {
        if(e instanceof UserError) return e.getMessage();
        LOG.warn("Request failed: {}",e.getClass().getSimpleName());
        return "Could not complete the request. Check the server and Firebase connection, then try again.";
    }
    private String notice(String message,boolean success) {
        return message.isBlank()?"":"<div role=\"status\" class=\"notice "+(success?"success":"error")+"\">"+esc(message)+"</div>";
    }

    @GetMapping({"/","/index.html"})
    ResponseEntity<String> home(HttpSession s) {
        return page(s,"home","Find construction professionals",Map.of(),HttpStatus.OK);
    }
    @GetMapping({"/register","/pages/register.html"})
    ResponseEntity<String> registerPage(HttpSession s) {
        if(user(s)!=null) return redirect("/dashboard");
        return page(s,"register","Create account",Map.of(),HttpStatus.OK);
    }
    @PostMapping("/register")
    ResponseEntity<String> register(HttpSession s,@RequestParam Map<String,String> form) {
        if(!valid(s,form.get("csrf"))) return forbidden(s);
        if(user(s)!=null) return redirect("/dashboard");
        try {
            store.register(new Registration(form.get("fullname"),form.get("email"),form.get("phone"),form.get("city"),form.get("password"),form.get("confirmPassword"),form.get("role")));
            s.setAttribute("flash","Registration successful! Log in to continue.");
            return redirect("/login");
        } catch(Exception e) {
            Map<String,String> v=new HashMap<>();
            v.put("NOTICE",notice(error(e),false));
            for(String field:List.of("fullname","email","phone","city")) v.put(field.toUpperCase(Locale.ROOT),esc(form.get(field)));
            v.put("OWNER_SELECTED","owner".equals(form.get("role"))?" selected":"");
            v.put("CONTRACTOR_SELECTED","contractor".equals(form.get("role"))?" selected":"");
            return page(s,"register","Create account",v,HttpStatus.BAD_REQUEST);
        }
    }
    @GetMapping({"/login","/pages/login.html"})
    ResponseEntity<String> loginPage(HttpSession s) {
        if(user(s)!=null) return redirect("/dashboard");
        String flash=Objects.toString(s.getAttribute("flash"),""); s.removeAttribute("flash");
        return page(s,"login","Log in",Map.of("NOTICE",notice(flash,true)),HttpStatus.OK);
    }
    @PostMapping("/login")
    ResponseEntity<String> login(HttpServletRequest request,HttpSession s,@RequestParam Map<String,String> form) {
        if(!valid(s,form.get("csrf"))) return forbidden(s);
        if(user(s)!=null) return redirect("/dashboard");
        try {
            User u=store.login(form.get("email"),form.get("password"));
            s.invalidate();
            request.getSession(true).setAttribute("user",u);
            return redirect("/dashboard");
        } catch(Exception e) {
            return page(s,"login","Log in",Map.of("NOTICE",notice(error(e),false),"EMAIL",esc(form.get("email"))),HttpStatus.BAD_REQUEST);
        }
    }
    @PostMapping("/logout")
    ResponseEntity<String> logout(HttpSession s,@RequestParam(value="csrf",required=false) String token) {
        if(!valid(s,token)) return forbidden(s);
        s.invalidate(); return redirect("/");
    }
    @GetMapping({"/contractors","/search","/pages/contractors.html"})
    ResponseEntity<String> contractors(HttpSession s,@RequestParam(defaultValue="") String city,@RequestParam(defaultValue="") String service) {
        Map<String,String> v=new HashMap<>();
        city=Validation.text(city); service=Validation.text(service);
        v.put("CITY",esc(city)); v.put("SERVICE_OPTIONS",Pages.options(Validation.SERVICES,service,"All services"));
        try {
            if(city.length()>100 || (!service.isBlank()&&!Validation.SERVICES.contains(service))) throw new UserError("Enter a valid city and service.");
            List<Contractor> found=store.search(city,service);
            v.put("COUNT",found.size()+" professional"+(found.size()==1?"":"s")+" found");
            StringBuilder cards=new StringBuilder();
            for(Contractor c:found) cards.append(Pages.card(c,user(s)!=null));
            v.put("CARDS",found.isEmpty()?"<div class=\"empty\"><h3>No matching professionals yet</h3><p>Try another city or service, or invite a contractor to create a profile.</p><a href=\"/contractors\" class=\"button secondary\">Clear filters</a></div>":cards.toString());
        } catch(Exception e) { v.put("NOTICE",notice(error(e),false)); }
        return page(s,"contractors","Find professionals",v,HttpStatus.OK);
    }
    @GetMapping("/dashboard")
    ResponseEntity<String> dashboard(HttpSession s) {
        User u=user(s); if(u==null) return redirect("/login");
        Map<String,String> v=userVars(u);
        String flash=Objects.toString(s.getAttribute("flash"),""); s.removeAttribute("flash");
        v.put("NOTICE",notice(flash,true));
        if("owner".equals(u.role())) return page(s,"owner","House owner dashboard",v,HttpStatus.OK);
        try { applyProfile(v,store.profile(u.uid())); }
        catch(Exception e) { v.put("NOTICE",notice(error(e),false)); applyProfile(v,null); }
        return page(s,"contractor","Contractor dashboard",v,HttpStatus.OK);
    }
    @PostMapping("/profile")
    ResponseEntity<String> profile(HttpSession s,@RequestParam Map<String,String> f) {
        User u=user(s); if(u==null) return redirect("/login");
        if(!valid(s,f.get("csrf"))||!"contractor".equals(u.role())) return forbidden(s);
        try {
            ProfileInput input=Validation.profile(f.get("service"),f.get("experience"),f.get("description"),"true".equals(f.get("availability")));
            store.saveProfile(u,input);
            s.setAttribute("flash",input.availability()?"Profile saved and published.":"Profile saved and hidden from search.");
            return redirect("/dashboard");
        } catch(Exception e) {
            Map<String,String> v=userVars(u);
            v.put("NOTICE",notice(error(e),false)); v.put("SERVICE_OPTIONS",Pages.options(Validation.SERVICES,f.get("service"),"Select your service"));
            v.put("EXPERIENCE",esc(f.get("experience"))); v.put("DESCRIPTION",esc(f.get("description")));
            v.put("CHECKED","true".equals(f.get("availability"))?" checked":"");
            v.put("PROFILE_STATUS","Review your changes");
            return page(s,"contractor","Contractor dashboard",v,HttpStatus.BAD_REQUEST);
        }
    }
    private Map<String,String> userVars(User u) {
        Map<String,String> v=new HashMap<>();
        v.put("FULLNAME",esc(u.fullname())); v.put("EMAIL",esc(u.email())); v.put("PHONE",esc(u.phone())); v.put("CITY",esc(u.city()));
        return v;
    }
    private void applyProfile(Map<String,String> v,Contractor c) {
        v.put("PROFILE_STATUS",c==null?"Not published":c.availability()?"Published · visible in search":"Hidden from search");
        v.put("SERVICE_OPTIONS",Pages.options(Validation.SERVICES,c==null?"":c.service(),"Select your service"));
        v.put("EXPERIENCE",c==null?"":String.valueOf(c.experience())); v.put("DESCRIPTION",c==null?"":esc(c.description()));
        v.put("CHECKED",c==null||c.availability()?" checked":"");
    }
    @GetMapping("/firebase-test")
    ResponseEntity<String> check() {
        if(demo) return ResponseEntity.ok("Demo mode — Firebase is not connected.");
        try { store.check(); return ResponseEntity.ok("Firebase Connected Successfully!"); }
        catch(Exception e) { LOG.warn("Firebase connection check failed: {}",e.getClass().getSimpleName()); return ResponseEntity.status(503).body("Firebase Connection Failed! Check credentials, clock and internet."); }
    }
}
