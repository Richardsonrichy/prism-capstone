FROM python:3.12-slim

WORKDIR /app

COPY mock_provider.py .

EXPOSE 9001 9002

CMD ["python", "mock_provider.py", "--port", "9001", "--name", "alpha"]
