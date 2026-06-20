#!/bin/bash
echo "🚀 Starting Task Manager local environment..."

docker stop dynamodb-local 2>/dev/null || true
docker rm dynamodb-local 2>/dev/null || true

echo "🗄️ Starting DynamoDB Local..."
docker run --name dynamodb-local \
  -p 8000:8000 \
  -d \
  amazon/dynamodb-local \
  -jar DynamoDBLocal.jar -inMemory -sharedDb

sleep 3

echo "📋 Creating task-manager table..."
aws dynamodb create-table \
  --table-name task-manager \
  --attribute-definitions \
    AttributeName=pk,AttributeType=S \
    AttributeName=sk,AttributeType=S \
    AttributeName=assigneeId,AttributeType=S \
    AttributeName=dueDate,AttributeType=S \
    AttributeName=boardId,AttributeType=S \
    AttributeName=status,AttributeType=S \
  --key-schema \
    AttributeName=pk,KeyType=HASH \
    AttributeName=sk,KeyType=RANGE \
  --global-secondary-indexes \
    "[{\"IndexName\":\"AssigneeIndex\",\"KeySchema\":[{\"AttributeName\":\"assigneeId\",\"KeyType\":\"HASH\"},{\"AttributeName\":\"dueDate\",\"KeyType\":\"RANGE\"}],\"Projection\":{\"ProjectionType\":\"ALL\"}},{\"IndexName\":\"BoardStatusIndex\",\"KeySchema\":[{\"AttributeName\":\"boardId\",\"KeyType\":\"HASH\"},{\"AttributeName\":\"status\",\"KeyType\":\"RANGE\"}],\"Projection\":{\"ProjectionType\":\"ALL\"}}]" \
  --billing-mode PAY_PER_REQUEST \
  --endpoint-url http://localhost:8000

echo "✅ Verifying..."
aws dynamodb list-tables --endpoint-url http://localhost:8000

echo ""
echo "✅ Done! Now run: sam build && sam local start-api --env-vars env.json"