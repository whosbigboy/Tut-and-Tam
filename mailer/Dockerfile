FROM python:3.12-alpine
WORKDIR /app
COPY main.py .
EXPOSE 8025
HEALTHCHECK --interval=20s --timeout=5s --retries=5 \
  CMD python -c "import urllib.request;urllib.request.urlopen('http://127.0.0.1:8025/health')" || exit 1
CMD ["python", "main.py"]
