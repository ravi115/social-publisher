# Run `gradle build` first: this image only packages the WAR.
FROM tomcat:11.0-jre25-temurin
LABEL org.opencontainers.image.title="social-publisher" \
      org.opencontainers.image.description="Publish to YouTube, LinkedIn and Instagram through one API. Embedded H2 by default; PostgreSQL or MySQL optional." \
      org.opencontainers.image.source="https://github.com/ravi115/social-publisher"

# No access log: its request lines would record OAuth login codes.
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
    && sed -i '/AccessLogValve/,/\/>/d' conf/server.xml \
    && useradd --system app \
    && mkdir -p /data \
    && chown -R app /data logs temp work webapps conf

COPY --chown=app build/libs/social-publisher-*.war webapps/social-publisher.war

ENV DB_DIR=/data
VOLUME /data
USER app
EXPOSE 8080
HEALTHCHECK --interval=30s --start-period=40s CMD curl -fs http://localhost:8080/social-publisher/actuator/health || exit 1
CMD ["catalina.sh", "run"]
