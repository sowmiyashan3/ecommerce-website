#!/bin/bash
# Runs as root, once, the first time the server boots.
# Log: /var/log/cloud-init-output.log (handy if the site doesn't come up).
set -euxo pipefail

dnf -y update
dnf -y install nginx

# The folder the website files live in. Step 4's deploy replaces its contents.
mkdir -p /var/www/ecommerce

# A placeholder page until the first real deploy.
cat > /var/www/ecommerce/index.html <<'HTML'
<!doctype html>
<html><head><meta charset="utf-8"><title>Ecommerce</title></head>
<body style="font-family:sans-serif;text-align:center;margin-top:20vh">
  <h1>The server is up 🎉</h1>
  <p>nginx is running. The React app arrives with the deploy workflow (Step 4).</p>
</body></html>
HTML

# Our own nginx config, replacing the default one.
cat > /etc/nginx/nginx.conf <<'NGINX'
user nginx;
worker_processes auto;
error_log /var/log/nginx/error.log;
pid /run/nginx.pid;

events {
    worker_connections 1024;
}

http {
    include       /etc/nginx/mime.types;
    default_type  application/octet-stream;
    access_log    /var/log/nginx/access.log;
    sendfile      on;
    server_tokens off;   # don't advertise the nginx version

    # Compress text files before sending them.
    gzip on;
    gzip_types text/css application/javascript application/json image/svg+xml;

    server {
        listen 80 default_server;
        server_name _;
        root  /var/www/ecommerce;
        index index.html;

        # CRA puts hashed files (main.3f2a1c.js) in /static/. The name changes
        # whenever the content does, so browsers may cache them for a year.
        location /static/ {
            expires 1y;
            add_header Cache-Control "public, immutable";
        }

        # index.html must never be cached, or users keep seeing the old app.
        location = /index.html {
            add_header Cache-Control "no-cache";
        }

        # React Router: /products/12 isn't a real file on disk, so send the
        # browser index.html and let React show the right page.
        location / {
            try_files $uri $uri/ /index.html;
        }
    }
}
NGINX

nginx -t
systemctl enable --now nginx
