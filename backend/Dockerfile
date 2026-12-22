# CI에서 테스트를 통과한 jar를 그대로 담는다: ./gradlew bootJar 뒤 docker build -t glucomate-api backend
FROM eclipse-temurin:21-jre-alpine AS layers
WORKDIR /build
COPY build/libs/glucomate-*-SNAPSHOT.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination out

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
# 잘 바뀌지 않는 것부터 (라이브러리 층은 다시 받지 않게)
COPY --from=layers /build/out/dependencies/ ./
COPY --from=layers /build/out/spring-boot-loader/ ./
COPY --from=layers /build/out/snapshot-dependencies/ ./
COPY --from=layers /build/out/application/ ./
USER app
ENV SPRING_PROFILES_ACTIVE=prod TZ=UTC JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s \
  CMD wget -qO- http://127.0.0.1:8080/api/v1/actuator/health || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
