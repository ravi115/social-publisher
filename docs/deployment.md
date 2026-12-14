# Deployment
The image is the unit of deployment: see [docker.md](docker.md).

The WAR also deploys to a standalone Tomcat 11 on Java 25, with the same environment variables.

Build inside the `social-publisher/` folder. It needs JDK 25, Gradle 9.8 and Docker (for the database tests).
