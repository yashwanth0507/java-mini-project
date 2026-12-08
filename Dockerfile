
FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

COPY src ./src
COPY lib ./lib

RUN mkdir -p out && \
    javac -cp "lib/*" -d out -sourcepath src src/server/WebServer.java

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/out ./out
COPY --from=build /app/lib ./lib
COPY web ./web

ENV PORT=8080

EXPOSE 8080

CMD ["java", "-cp", "out:lib/*", "server.WebServer"]
