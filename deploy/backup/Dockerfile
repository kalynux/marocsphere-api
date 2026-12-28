# marocsphere-backup: the daily copy of the database, and its restore (launch plan P1.12, D-87).
# From the image the stack runs MongoDB with: same tools, same version, and layers the host already has.
FROM mongo:8.0

RUN apt-get update \
    && apt-get install -y --no-install-recommends age ca-certificates rclone \
    && rm -rf /var/lib/apt/lists/*

COPY backup.sh /usr/local/bin/backup
RUN chmod 755 /usr/local/bin/backup && mkdir /work && chown mongodb:mongodb /work

# The encrypted copy waits here until it is sent.
WORKDIR /work
USER mongodb

ENTRYPOINT ["/usr/local/bin/backup"]
CMD ["daily"]
