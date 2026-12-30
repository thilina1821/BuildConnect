package com.buildconnect;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Pages {
    private static final Pattern TOKEN=Pattern.compile("\\{\\{([A-Z_]+)}}");
    static String escape(Object value) {
        return Objects.toString(value,"").replace("&","&amp;").replace("<","&lt;")
                .replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");
    }
    static String render(String name, Map<String,String> vars) {
        try(InputStream in=Pages.class.getResourceAsStream("/templates/"+name+".html")) {
            if(in==null) throw new IllegalStateException("Missing template: "+name);
            String source=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            Matcher matcher=TOKEN.matcher(source);
            StringBuffer out=new StringBuffer();
            while(matcher.find()) matcher.appendReplacement(out,Matcher.quoteReplacement(vars.getOrDefault(matcher.group(1),"")));
            return matcher.appendTail(out).toString();
        } catch(Exception e) { throw new IllegalStateException("Could not render page",e); }
    }
    static String options(List<String> options,String selected,String first) {
        StringBuilder html=new StringBuilder("<option value=\"\">"+escape(first)+"</option>");
        for(String opt:options) html.append("<option").append(opt.equals(selected)?" selected":"")
                .append(" value=\"").append(escape(opt)).append("\">").append(escape(opt)).append("</option>");
        return html.toString();
    }
    static String cityList() {
        StringBuilder b=new StringBuilder();
        for(String city:Validation.CITIES) b.append("<option value=\"").append(escape(city)).append("\">");
        return b.toString();
    }
    static String card(Contractor c, boolean showContact) {
        String initials=c.fullname().isBlank()?"C":c.fullname().substring(0,1).toUpperCase(Locale.ROOT);
        String phone=c.phone().replaceAll("[^+0-9]","");
        String contact="<a class=\"button secondary\" href=\"/login\">Log in to contact</a>";
        if(showContact) {
            contact="<span class=\"muted\">No phone listed</span>";
            if(phone.matches("\\+?[0-9]{7,15}")) {
                contact="<a class=\"button secondary\" href=\"tel:"+escape(phone)+"\">Call "+escape(c.phone())+"</a>";
                String wa=phone.startsWith("+")?phone.substring(1):phone.startsWith("0")&&phone.length()==10?"94"+phone.substring(1):"";
                if(wa.matches("[0-9]{8,15}")) contact+=" <a class=\"button quiet\" href=\"https://wa.me/"+wa+"\" target=\"_blank\" rel=\"noopener noreferrer\">WhatsApp</a>";
            }
        }
        return "<article class=\"contractor-card\"><div class=\"contractor-top\"><span class=\"avatar\">"+escape(initials)+"</span><div><h3>"+escape(c.fullname())+"</h3><p class=\"muted\">"+escape(c.service())+"</p></div></div><div class=\"facts\"><span>"+escape(c.city())+"</span><span>"+c.experience()+" years of experience</span></div><p class=\"description\">"+escape(c.description())+"</p><div class=\"contact\">"+contact+"</div></article>";
    }
}
