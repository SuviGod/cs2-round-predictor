#!/bin/bash
apt-get update -y
apt-get install -y docker.io
systemctl enable docker
systemctl start docker
sleep 5
docker run -d --restart always --name cs2-predictor-inference --dns 8.8.8.8 \
  sulimaivan/cs2-predictor-inference:latest
