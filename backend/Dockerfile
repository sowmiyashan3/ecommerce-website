# One Dockerfile for all services, pass SERVICE as a build arg

FROM maven:3.9-eclipse-temurin-17 AS build
ARG SERVICE
WORKDIR /src
COPY pom.xml .
COPY common common
COPY auth-service auth-service
COPY user-service user-service
COPY product-service product-service
COPY cart-service cart-service
COPY order-service order-service
COPY payment-service payment-service
COPY chat-service chat-service
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl ${SERVICE} -am package -DskipTests

FROM eclipse-temurin:17-jre
ARG SERVICE
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /src/${SERVICE}/target/app.jar app.jar
USER app
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
