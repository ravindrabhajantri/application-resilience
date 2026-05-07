ARG PARENT_IMAGE=eclipse-temurin
ARG PARENT_VERSION=17-jre-alpine
FROM ${PARENT_IMAGE}:${PARENT_VERSION}

ENV DEMO_JAR_LOCATION="/opt/demo/service"

USER root

# create user in Alpine
RUN addgroup -S ravi && adduser -S ravi -G ravi

RUN mkdir -p $DEMO_JAR_LOCATION \
    && chown -R ravi:ravi $DEMO_JAR_LOCATION

USER ravi

COPY target/service-a-3.0.jar ${DEMO_JAR_LOCATION}/service-a-3.0.jar

EXPOSE 8080

ENTRYPOINT ["java","-jar","/opt/demo/service/service-a-3.0.jar"]