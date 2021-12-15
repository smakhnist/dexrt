FROM adoptopenjdk:11-jre-hotspot

WORKDIR /var/dexrt

COPY /target/dexrt-1.0.jar dexrt.jar

ENTRYPOINT ["java", "-jar", "dexrt.jar"]