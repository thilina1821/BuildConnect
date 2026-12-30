# Verification
- All Java source files compiled successfully for Java 17 using Eclipse Java Compiler with Spring Boot 3.5.8, Spring Framework 6.2.14, Firebase Admin 9.4.3 and supporting API jars.
- Spring Boot started using its embedded Tomcat in the explicit demo profile.
- Automated HTTP smoke test passed: home and CSS, owner and contractor registration, invalid password rejection, login, role authorization, contractor profile publish and hide, city and service search, contact privacy, HTML escaping, logout and demo health.
- `tests/smoke_demo.py` reproduces the test against a fresh running demo server using Python 3 standard library only. Test email addresses are demo-only; restart after running to clear data.
- Full Maven package build was not completed in the preparation environment because downloading the entire Maven dependency tree was slow. The supplied pom.xml retains the original Spring Boot and Firebase Admin versions.
- Live Firebase registration, sign-in and writes were not tested here: the user's private key and Web API key remain on their own computer. Use the real Firebase run steps in README.md and the presentation sequence to verify them.
