
FROM amazoncorretto:17.0.21-alpine3.24

# Install required dependencies
RUN apk add --no-cache bash alpine-sdk cmake openssl-dev openssl

# Create a non-root user
RUN adduser -D user
USER user