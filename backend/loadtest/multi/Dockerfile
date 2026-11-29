# 빌드 컨텍스트는 build/libs. .env 등 다른 파일은 이미지 빌드에 전달되지 않는다.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY repl4y-0.0.1-SNAPSHOT.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
