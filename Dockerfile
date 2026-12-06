FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY src src
RUN mkdir -p out && javac -encoding UTF-8 -d out \
    src/lab/*.java \
    src/lab/model/*.java \
    src/lab/store/*.java \
    src/lab/service/*.java \
    src/lab/web/*.java \
    src/lab/view/*.java

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/out out
COPY public public
EXPOSE 8080
CMD ["java", "-cp", "out", "lab.Main"]
