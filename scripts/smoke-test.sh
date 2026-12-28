#!/usr/bin/env bash
# 端到端冒烟测试：注册 → 登录 → 加购 → 地址 → 下单 → 支付 → 发货 → 收货
# 另含：取消回滚库存、超时自动取消、并发下单防超卖、权限校验
set -uo pipefail

BASE="${BASE:-http://localhost:8080}"
MYSQL="${MYSQL:-/usr/local/mysql/bin/mysql}"
MYSQL_ARGS="${MYSQL_ARGS:--uroot -h127.0.0.1 -P3307 mall}"

PASS=0
FAIL=0

check() { # check <desc> <actual> <expected>
  if [ "$2" = "$3" ]; then
    echo "  [PASS] $1"
    PASS=$((PASS + 1))
  else
    echo "  [FAIL] $1 (actual=$2 expected=$3)"
    FAIL=$((FAIL + 1))
  fi
}

json() { # json <field-path e.g. data.token>
  python3 -c "
import json,sys
d=json.load(sys.stdin)
for k in '$1'.split('.'):
    d = d[int(k)] if isinstance(d, list) else d.get(k)
print(d if d is not None else '')
"
}

echo "== 1. 注册与登录 =="
USER="smoke_$(date +%s)"
REG=$(curl -s -X POST "$BASE/api/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$USER\",\"password\":\"123456\",\"nickname\":\"冒烟用户\"}")
check "注册成功" "$(echo "$REG" | json code)" "200"

LOGIN=$(curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$USER\",\"password\":\"123456\"}")
TOKEN=$(echo "$LOGIN" | json data.token)
check "登录成功" "$(echo "$LOGIN" | json code)" "200"
AUTH="Authorization: Bearer $TOKEN"

ADMIN_LOGIN=$(curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"123456"}')
ADMIN_TOKEN=$(echo "$ADMIN_LOGIN" | json data.token)
ADMIN_AUTH="Authorization: Bearer $ADMIN_TOKEN"
check "管理员登录" "$(echo "$ADMIN_LOGIN" | json code)" "200"

check "无 token 访问 /auth/me 返回 401" \
  "$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/auth/me")" "401"
check "普通用户访问后台返回 403" \
  "$(curl -s -o /dev/null -w '%{http_code}' -H "$AUTH" "$BASE/api/admin/dashboard")" "403"

echo "== 2. 商品与购物车 =="
PROD=$(curl -s "$BASE/api/products/1")
check "商品详情" "$(echo "$PROD" | json code)" "200"
STOCK_BEFORE=$(echo "$PROD" | json data.stock)

check "加入购物车" "$(curl -s -X POST "$BASE/api/cart" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}' | json code)" "200"
CART=$(curl -s "$BASE/api/cart" -H "$AUTH")
CART_ID=$(echo "$CART" | json data.items.0.id)
check "购物车合计正确" "$(echo "$CART" | json data.checkedAmount)" "7998.0"

echo "== 3. 地址与下单 =="
ADDR=$(curl -s -X POST "$BASE/api/addresses" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"receiverName":"张三","phone":"13800138000","province":"北京市","city":"北京市","district":"朝阳区","detail":"测试路1号","isDefault":1}')
ADDR_ID=$(echo "$ADDR" | json data.id)
check "新增地址" "$(echo "$ADDR" | json code)" "200"

ORDER=$(curl -s -X POST "$BASE/api/orders" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"addressId\":$ADDR_ID,\"cartItemIds\":[$CART_ID]}")
ORDER_NO=$(echo "$ORDER" | json data.orderNo)
check "提交订单" "$(echo "$ORDER" | json code)" "200"
check "订单金额正确" "$(echo "$ORDER" | json data.payAmount)" "7998.0"
check "下单后购物车已清空" "$(curl -s "$BASE/api/cart" -H "$AUTH" | json data.items)" "[]"
check "下单后库存扣减" "$(curl -s "$BASE/api/products/1" | json data.stock)" "$((STOCK_BEFORE - 2))"

echo "== 4. 模拟支付 → 发货 → 收货 =="
check "支付成功" "$(curl -s -X POST "$BASE/api/orders/$ORDER_NO/pay" -H "$AUTH" | json data.status)" "PAID"
check "重复支付幂等" "$(curl -s -X POST "$BASE/api/payments/$ORDER_NO/mock-success" -H "$AUTH" | json code)" "200"
check "后台仪表盘" "$(curl -s -H "$ADMIN_AUTH" "$BASE/api/admin/dashboard" | json code)" "200"
check "后台发货" "$(curl -s -X POST "$BASE/api/admin/orders/$ORDER_NO/ship" -H "$ADMIN_AUTH" | json code)" "200"
check "确认收货" "$(curl -s -X POST "$BASE/api/orders/$ORDER_NO/confirm" -H "$AUTH" | json code)" "200"
check "订单状态 COMPLETED" "$(curl -s "$BASE/api/orders/$ORDER_NO" -H "$AUTH" | json data.status)" "COMPLETED"
check "非法流转（已完成订单取消）" "$(curl -s -X POST "$BASE/api/orders/$ORDER_NO/cancel" -H "$AUTH" | json code)" "409"

echo "== 5. 取消订单回滚库存 =="
STOCK_BEFORE=$(curl -s "$BASE/api/products/2" | json data.stock)
O2=$(curl -s -X POST "$BASE/api/orders" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"addressId\":$ADDR_ID,\"productId\":2,\"quantity\":3}")
O2_NO=$(echo "$O2" | json data.orderNo)
check "立即购买下单" "$(echo "$O2" | json code)" "200"
check "取消订单" "$(curl -s -X POST "$BASE/api/orders/$O2_NO/cancel" -H "$AUTH" | json code)" "200"
check "取消后库存回滚" "$(curl -s "$BASE/api/products/2" | json data.stock)" "$STOCK_BEFORE"

echo "== 6. 超时未支付订单自动取消 =="
O3=$(curl -s -X POST "$BASE/api/orders" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"addressId\":$ADDR_ID,\"productId\":3,\"quantity\":1}")
O3_NO=$(echo "$O3" | json data.orderNo)
$MYSQL $MYSQL_ARGS -e "UPDATE orders SET create_time = NOW() - INTERVAL 40 MINUTE WHERE order_no='$O3_NO';" >/dev/null 2>&1
check "超时订单支付被拒绝" "$(curl -s -X POST "$BASE/api/orders/$O3_NO/pay" -H "$AUTH" | json code)" "409"
check "超时订单已自动取消" "$(curl -s "$BASE/api/orders/$O3_NO" -H "$AUTH" | json data.status)" "CANCELLED"

echo "== 7. 并发下单防超卖 =="
P_CONC=$(curl -s -X POST "$BASE/api/admin/products" -H "$ADMIN_AUTH" -H 'Content-Type: application/json' \
  -d '{"name":"并发测试商品","subtitle":"库存3","categoryId":11,"mainImage":"/seed/p1.svg","images":["/seed/p1.svg"],"price":10.00,"stock":3,"detail":"","status":1}')
P_CONC_ID=$(echo "$P_CONC" | json data.id)
TMP=$(mktemp -d)
for i in $(seq 1 10); do
  curl -s -X POST "$BASE/api/orders" -H "$AUTH" -H 'Content-Type: application/json' \
    -d "{\"addressId\":$ADDR_ID,\"productId\":$P_CONC_ID,\"quantity\":1}" > "$TMP/$i.json" &
done
wait
SUCCESS=$(grep -l '"code":200' "$TMP"/*.json | wc -l | tr -d ' ')
rm -rf "$TMP"
check "10 并发抢 3 库存，成功订单数=3" "$SUCCESS" "3"
check "并发后库存=0" "$(curl -s "$BASE/api/products/$P_CONC_ID" | json data.stock)" "0"

echo ""
echo "结果: PASS=$PASS FAIL=$FAIL"
[ "$FAIL" -eq 0 ]
