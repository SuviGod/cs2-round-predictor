docker build -t sulimaivan/cs2-gsi-bridge:latest .
docker run --rm -p 8080:8080 --name cs2-gsi-bridge sulimaivan/cs2-gsi-bridge:latest
