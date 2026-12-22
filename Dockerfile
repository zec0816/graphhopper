# New Year PT fare demo (reader-gtfs/config-newyear-demo.yml)
# Build: docker build -t graphhopper-newyear-demo .
# Run:   docker run --rm -p 8989:8989 graphhopper-newyear-demo

FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /graphhopper
COPY . .
RUN mvn -B package -DskipTests -pl web -am

FROM eclipse-temurin:25-jre-jammy
WORKDIR /graphhopper

ENV TZ=Asia/Kuala_Lumpur
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

COPY --from=build /graphhopper/web/target/graphhopper-web-12.0-SNAPSHOT.jar web/target/graphhopper-web-12.0-SNAPSHOT.jar
COPY reader-gtfs/config-newyear-demo.yml reader-gtfs/config-newyear-demo.yml
COPY reader-gtfs/files/beatty.osm reader-gtfs/files/beatty.osm
COPY reader-gtfs/files/newyear-feed reader-gtfs/files/newyear-feed

EXPOSE 8989

CMD ["java", "-Duser.timezone=Asia/Kuala_Lumpur", "-Xmx1g", "-jar", "web/target/graphhopper-web-12.0-SNAPSHOT.jar", "server", "reader-gtfs/config-newyear-demo.yml"]