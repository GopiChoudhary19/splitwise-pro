FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# The tests need Docker, which isn't available while an image is being built.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && cp target/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination layers

FROM eclipse-temurin:25-jre AS app
WORKDIR /app
RUN useradd --system app && chown app /app
COPY --from=build /build/layers/dependencies/ ./
COPY --from=build /build/layers/spring-boot-loader/ ./
COPY --from=build /build/layers/snapshot-dependencies/ ./
COPY --from=build /build/layers/application/ ./
USER app
# Sized for a small server with 512 MB of memory. The startup cache below needs the fixed heap: without -Xms, Java can
# choose a starting heap that is too small to load it, and then refuses to start.
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xms64m -Xmx224m -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

FROM app
# Starts the app once, without a database, and records what Java loaded. Later starts read that instead of redoing it.
RUN java -XX:AOTCacheOutput=app.aot -Dspring.context.exit=onRefresh -jar app.jar \
    --spring.flyway.enabled=false --spring.jpa.hibernate.ddl-auto=none --spring.jpa.database=postgresql \
    --spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false
ENTRYPOINT ["java", "-XX:AOTCache=app.aot", "-jar", "app.jar"]
