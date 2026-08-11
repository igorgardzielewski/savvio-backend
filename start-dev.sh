#!/bin/bash

# 🚀 Savvio Development Environment Startup Script

echo "🔧 Savvio Dev Environment Setup"
echo "================================"
echo ""

# Colors
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 1. Check and start Mailpit
echo "📧 Checking Mailpit..."
if lsof -Pi :1025 -sTCP:LISTEN -t >/dev/null 2>&1; then
    echo -e "${GREEN}✅ Mailpit already running${NC}"
else
    echo -e "${YELLOW}⚙️  Starting Mailpit...${NC}"
    /opt/homebrew/opt/mailpit/bin/mailpit --smtp=127.0.0.1:1025 --listen=127.0.0.1:8025 > /tmp/mailpit.log 2>&1 &
    MAILPIT_PID=$!
    sleep 2

    if lsof -Pi :1025 -sTCP:LISTEN -t >/dev/null 2>&1; then
        echo -e "${GREEN}✅ Mailpit started (PID: $MAILPIT_PID)${NC}"
        echo "   📬 Web UI: http://localhost:8025"
    else
        echo -e "${RED}❌ Failed to start Mailpit${NC}"
        echo "   Check logs: tail -f /tmp/mailpit.log"
        exit 1
    fi
fi

echo ""

# 2. Check PostgreSQL
echo "🐘 Checking PostgreSQL..."
if pg_isready -h localhost -p 5432 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ PostgreSQL is running${NC}"
else
    echo -e "${RED}❌ PostgreSQL is not running${NC}"
    echo -e "${YELLOW}   Please start PostgreSQL:${NC}"
    echo "   brew services start postgresql@14"
    exit 1
fi

echo ""

# 3. Kill any process on port 8080
echo "🔍 Checking port 8080..."
if lsof -Pi :8080 -sTCP:LISTEN -t >/dev/null 2>&1; then
    echo -e "${YELLOW}⚠️  Port 8080 is in use, killing process...${NC}"
    lsof -ti:8080 | xargs kill -9 2>/dev/null
    sleep 1
    echo -e "${GREEN}✅ Port 8080 is now free${NC}"
else
    echo -e "${GREEN}✅ Port 8080 is available${NC}"
fi

echo ""
echo "================================"
echo "🎉 Environment ready!"
echo ""
echo "📌 Next steps:"
echo "   1. Check Mailpit: http://localhost:8025"
echo "   2. Start Spring Boot:"
echo "      ./gradlew bootRun"
echo ""
echo "================================"

