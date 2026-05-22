FROM redpandadata/redpanda:latest

COPY --chmod=755 entrypoint.sh /entrypoint.sh

EXPOSE 9092 9093

ENTRYPOINT ["/entrypoint.sh"]
