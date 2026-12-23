#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
实验二《抢单与进度跟踪》接口验收与反例/并发测试脚本（仅使用 Python 标准库）。
前提：项目已启动在 http://127.0.0.1:8080，且 dorm_repair_day02 数据库为初始空库。
运行：python docs/api-test-day02.py
输出：docs/day02-test-raw.json（完整请求/响应/断言记录）并打印摘要。
"""
import http.client
import json
import os
import sys
import threading

HOST = "127.0.0.1"
PORT = 8080
BASE = f"http://{HOST}:{PORT}"
OUT_DIR = os.path.dirname(os.path.abspath(__file__))

RESULTS = []


def call(method, path, key=None, body=None):
    conn = http.client.HTTPConnection(HOST, PORT, timeout=30)
    headers = {}
    if key is not None:
        headers["X-Demo-Key"] = key
    data = None
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json; charset=utf-8"
    conn.request(method, path, body=data, headers=headers)
    resp = conn.getresponse()
    raw = resp.read().decode("utf-8")
    status = resp.status
    conn.close()
    try:
        parsed = json.loads(raw) if raw else None
    except Exception:
        parsed = raw
    return status, parsed


def record(case, actor, method, path, key, body, expect, status, resp, notes="", extra=None):
    ok = (status == expect)
    item = {
        "case": case, "actor": actor, "method": method, "path": path,
        "requestKey": key, "requestBody": body, "expectedStatus": expect,
        "actualStatus": status, "response": resp, "ok": ok, "notes": notes,
    }
    if extra:
        item["extra"] = extra
    RESULTS.append(item)
    print(f"[{'PASS' if ok else 'FAIL'}] {case} | {actor} {method} {path} -> {status} (期望 {expect})")
    if not ok:
        print("   response:", json.dumps(resp, ensure_ascii=False))
        raise AssertionError(f"{case} 状态码不符: {status} != {expect}")


def must(cond, msg):
    if not cond:
        print("   ASSERT FAIL:", msg)
        raise AssertionError(msg)


def brief(resp):
    if isinstance(resp, list):
        return f"list[{len(resp)}]"
    if isinstance(resp, dict):
        keys = ["id", "status", "workerId", "message", "fields"]
        return {k: resp[k] for k in keys if k in resp}
    return resp


# ============================================================
# 一、完整四步流程（任务 6 的 1~6 步）
# ============================================================
create_body = {"category": "PLUMBING", "room": "3栋 402", "description": "水龙头漏水"}
st, resp = call("POST", "/api/orders", "student-101", create_body)
record("完整流程-1 学生提交报修", "student-101", "POST", "/api/orders", "student-101", create_body, 201, st, resp)
order1 = resp["id"]
must(resp["status"] == "OPEN" and resp["studentId"] == 101 and resp["workerId"] is None,
     "新工单应为 OPEN、studentId=101、workerId=null")
print(f"   -> 生成工单 id={order1}, status={resp['status']}, workerId={resp['workerId']}")

# 实验一回归：学生查看本人报修
st, resp = call("GET", "/api/orders/mine", "student-101")
record("实验一回归 学生查看本人报修", "student-101", "GET", "/api/orders/mine", "student-101", None, 200, st, resp)
must(any(o["id"] == order1 for o in resp), "mine 应包含新工单")

# 待接池（worker-201）
st, resp = call("GET", "/api/orders/available", "worker-201")
record("完整流程-2 维修员查看待接单", "worker-201", "GET", "/api/orders/available", "worker-201", None, 200, st, resp)
must(any(o["id"] == order1 and o["status"] == "OPEN" for o in resp), "available 应包含新工单且状态 OPEN")
must(all(o["status"] == "OPEN" for o in resp), "available 只应返回 OPEN 工单")
must([o["id"] for o in resp] == sorted(o["id"] for o in resp), "available 应按 id 升序")
print("   -> available ids =", [o["id"] for o in resp])

# 抢单（worker-201）
st, resp = call("POST", f"/api/orders/{order1}/claim", "worker-201")
record("完整流程-3 维修员抢单", "worker-201", "POST", f"/api/orders/{order1}/claim", "worker-201", None, 200, st, resp)
must(resp["status"] == "ASSIGNED" and resp["workerId"] == 201, "抢单后应为 ASSIGNED 且 workerId=201")
print(f"   -> 工单 {order1}: status={resp['status']}, workerId={resp['workerId']}")

# 抢单后：待接池不再有它，201 的任务列表有它
st, avail_after_claim = call("GET", "/api/orders/available", "worker-201")
must(all(o["id"] != order1 for o in avail_after_claim), "待接池不应再包含已抢工单")
st, tasks_201 = call("GET", "/api/orders/tasks", "worker-201")
record("完整流程-3a 维修员查看本人任务", "worker-201", "GET", "/api/orders/tasks", "worker-201", None, 200, st, tasks_201)
must(any(o["id"] == order1 for o in tasks_201), "201 任务列表应包含刚抢到的工单")
print("   -> 抢单后 available ids =", [o["id"] for o in avail_after_claim], "; 201 tasks ids =", [o["id"] for o in tasks_201])

# 开工（worker-201）
start_body = {"note": "到场检查，定位漏点"}
st, resp = call("POST", f"/api/orders/{order1}/start", "worker-201", start_body)
record("完整流程-4 负责人开工", "worker-201", "POST", f"/api/orders/{order1}/start", "worker-201", start_body, 200, st, resp)
must(resp["status"] == "IN_PROGRESS" and resp["workerId"] == 201, "开工后应为 IN_PROGRESS")
print(f"   -> 工单 {order1}: status={resp['status']}, workerId={resp['workerId']}")

# 完工（worker-201）
finish_body = {"note": "更换接头，试水正常"}
st, resp = call("POST", f"/api/orders/{order1}/finish", "worker-201", finish_body)
record("完整流程-5 负责人完工", "worker-201", "POST", f"/api/orders/{order1}/finish", "worker-201", finish_body, 200, st, resp)
must(resp["status"] == "DONE" and resp["workerId"] == 201, "完工后应为 DONE 且 workerId=201")
print(f"   -> 工单 {order1}: status={resp['status']}, workerId={resp['workerId']}")

# 学生查看历史
st, hist1 = call("GET", f"/api/orders/{order1}/history", "student-101")
record("完整流程-6 学生查看工单历史", "student-101", "GET", f"/api/orders/{order1}/history", "student-101", None, 200, st, hist1)
must(isinstance(hist1, list) and len(hist1) == 4, "完整流程历史应恰好 4 条")
expected_hist = [
    ("CREATE", 101, "OPEN", "提交报修"),
    ("CLAIM", 201, "ASSIGNED", "维修员 201"),
    ("START", 201, "IN_PROGRESS", "到场检查，定位漏点"),
    ("FINISH", 201, "DONE", "更换接头，试水正常"),
]
for i, (e, row) in enumerate(zip(expected_hist, hist1), 1):
    actual = (row.get("action"), row.get("actorId"), row.get("status"), row.get("note"))
    must(actual == e, f"历史第 {i} 条不符: {actual} != {e}")
    must("orderId" not in row, f"历史第 {i} 条不应包含 orderId（@JsonIgnore 未生效）")
    must(row.get("id") is not None and row.get("createdAt") is not None, "历史记录应有 id 和 createdAt")
must([r["id"] for r in hist1] == sorted(r["id"] for r in hist1), "历史应按事件 id 升序")
print("   -> 历史 4 条:", json.dumps(hist1, ensure_ascii=False))

# 补充：当前负责人 201 也能查历史，非负责人 202 不能查
st, hist201 = call("GET", f"/api/orders/{order1}/history", "worker-201")
record("补充 当前负责人查看历史", "worker-201", "GET", f"/api/orders/{order1}/history", "worker-201", None, 200, st, hist201)
must(len(hist201) == 4, "负责人查看历史应返回 4 条")
st, resp = call("GET", f"/api/orders/{order1}/history", "worker-202")
record("补充 非负责人维修员查看历史", "worker-202", "GET", f"/api/orders/{order1}/history", "worker-202", None, 403, st, resp)

# ============================================================
# 二、异常、越权与并发验证（任务 6 表格）
# ============================================================

# 新建工单 2 用于反例 1、2、5、7
st, resp = call("POST", "/api/orders", "student-101", {"category": "ELECTRICAL", "room": "5栋 201", "description": "插座没电"})
must(st == 201, "创建反例工单 2 失败")
order2 = resp["id"]
print(f"\n反例工单 2 id={order2}（student-101 提交）")

# 反例 1：201 抢到一张单后直接完工 -> 409，状态仍 ASSIGNED，历史只有 CREATE、CLAIM
st, resp = call("POST", f"/api/orders/{order2}/claim", "worker-201")
must(st == 200 and resp["status"] == "ASSIGNED", "反例 1 前置抢单失败")
st, before_tasks = call("GET", "/api/orders/tasks", "worker-201")
st, before_hist2 = call("GET", f"/api/orders/{order2}/history", "student-101")
must(len(before_hist2) == 2, "抢单后历史应为 CREATE、CLAIM 两条")
st, resp = call("POST", f"/api/orders/{order2}/finish", "worker-201", {"note": "抢完直接完工"})
record("反例1 201抢单后未开工直接完工", "worker-201", "POST", f"/api/orders/{order2}/finish", "worker-201", {"note": "抢完直接完工"}, 409, st, resp)
st, order2_now = call("GET", "/api/orders/mine", "student-101")
order2_now = next(o for o in order2_now if o["id"] == order2)
st, after_hist2 = call("GET", f"/api/orders/{order2}/history", "student-101")
st, after_tasks = call("GET", "/api/orders/tasks", "worker-201")
must(order2_now["status"] == "ASSIGNED" and order2_now["workerId"] == 201, "反例 1 失败后状态应仍为 ASSIGNED/201")
must(len(after_hist2) == 2 and [r["action"] for r in after_hist2] == ["CREATE", "CLAIM"], "反例 1 失败后历史应仍只有 CREATE、CLAIM")
must([o["id"] for o in after_tasks] == [o["id"] for o in before_tasks], "反例 1 失败后 201 任务列表不应改变")
RESULTS[-1]["extra"] = {
    "orderAfter": brief(order2_now),
    "historyAfter": [{"action": r["action"], "actorId": r["actorId"], "status": r["status"], "note": r["note"]} for r in after_hist2],
    "tasks201Unchanged": True,
}
print(f"   -> 失败后工单 {order2}: status={order2_now['status']}, workerId={order2_now['workerId']}, 历史条数={len(after_hist2)}")

# 反例 2：202 尝试给 201 负责的工单开工 -> 403，历史无新增
st, resp = call("POST", f"/api/orders/{order2}/start", "worker-202", {"note": "越权开工"})
record("反例2 非负责人202给201的工单开工", "worker-202", "POST", f"/api/orders/{order2}/start", "worker-202", {"note": "越权开工"}, 403, st, resp)
st, after_hist2 = call("GET", f"/api/orders/{order2}/history", "student-101")
st, order2_now = call("GET", "/api/orders/mine", "student-101")
order2_now = next(o for o in order2_now if o["id"] == order2)
must(len(after_hist2) == 2 and order2_now["status"] == "ASSIGNED", "反例 2 失败后历史与状态不应变化")
st, tasks_202 = call("GET", "/api/orders/tasks", "worker-202")
must(all(o["id"] != order2 for o in tasks_202), "202 的任务列表不应出现 201 的工单")
RESULTS[-1]["extra"] = {"historyCountAfter": len(after_hist2), "statusAfter": order2_now["status"], "worker202TaskIds": [o["id"] for o in tasks_202]}
print(f"   -> 202 任务列表 ids={[o['id'] for o in tasks_202]}；历史仍 {len(after_hist2)} 条，状态 {order2_now['status']}")

# 反例 3：102 查询 101 的工单历史 -> 403
st, resp = call("GET", f"/api/orders/{order1}/history", "student-102")
record("反例3 学生102查询学生101的工单历史", "student-102", "GET", f"/api/orders/{order1}/history", "student-102", None, 403, st, resp)

# 反例 4：201 对已完成工单再次完工 -> 409，历史仍四条
st, resp = call("POST", f"/api/orders/{order1}/finish", "worker-201", {"note": "重复完工"})
record("反例4 201对已完成工单再次完工", "worker-201", "POST", f"/api/orders/{order1}/finish", "worker-201", {"note": "重复完工"}, 409, st, resp)
st, hist_after = call("GET", f"/api/orders/{order1}/history", "student-101")
must(len(hist_after) == 4 and [r["action"] for r in hist_after] == ["CREATE", "CLAIM", "START", "FINISH"], "反例 4 后历史应仍为 4 条")
RESULTS[-1]["extra"] = {"historyCountAfter": len(hist_after), "actions": [r["action"] for r in hist_after]}
print(f"   -> 失败后历史条数={len(hist_after)}，actions={[r['action'] for r in hist_after]}")

# 反例 5：给开工接口传入空白 note -> 400，提示 note 校验失败，状态与历史不变
st, resp = call("POST", f"/api/orders/{order2}/start", "worker-201", {"note": ""})
record("反例5 开工接口空白 note 校验", "worker-201", "POST", f"/api/orders/{order2}/start", "worker-201", {"note": ""}, 400, st, resp)
must(isinstance(resp, dict) and "note" in (resp.get("fields") or {}), "400 响应 fields 应包含 note 校验信息")
st, after_hist2 = call("GET", f"/api/orders/{order2}/history", "student-101")
st, order2_now = call("GET", "/api/orders/mine", "student-101")
order2_now = next(o for o in order2_now if o["id"] == order2)
must(len(after_hist2) == 2 and order2_now["status"] == "ASSIGNED", "反例 5 失败后历史与状态不应变化")
RESULTS[-1]["extra"] = {"fields": resp.get("fields"), "historyCountAfter": len(after_hist2), "statusAfter": order2_now["status"]}
print(f"   -> 400 响应: {json.dumps(resp, ensure_ascii=False)}；历史仍 {len(after_hist2)} 条")

# 反例 5b：note 空白字符串（全空格）同样 400（补充）
st, resp = call("POST", f"/api/orders/{order2}/start", "worker-201", {"note": "   "})
record("补充 开工接口全空格 note 校验", "worker-201", "POST", f"/api/orders/{order2}/start", "worker-201", {"note": "   "}, 400, st, resp)
must("note" in (resp.get("fields") or {}), "全空格 note 应触发 @NotBlank")

# 反例 6：维修员抢一张不存在的工单 -> 404
st, resp = call("POST", "/api/orders/999999/claim", "worker-201")
record("反例6 维修员抢不存在的工单", "worker-201", "POST", "/api/orders/999999/claim", "worker-201", None, 404, st, resp)

# 反例 7：学生尝试抢单 -> 403
st, before_tasks = call("GET", "/api/orders/tasks", "worker-201")
st, resp = call("POST", f"/api/orders/{order2}/claim", "student-101")
record("反例7 学生尝试抢单", "student-101", "POST", f"/api/orders/{order2}/claim", "student-101", None, 403, st, resp)
st, after_hist2 = call("GET", f"/api/orders/{order2}/history", "student-101")
must(len(after_hist2) == 2, "学生抢单失败后历史不应增加")
RESULTS[-1]["extra"] = {"historyCountAfter": len(after_hist2)}

# 补充：学生访问待接池 / 维修员访问学生报修接口 -> 403
st, resp = call("GET", "/api/orders/available", "student-101")
record("补充 学生访问待接池", "student-101", "GET", "/api/orders/available", "student-101", None, 403, st, resp)
st, resp = call("GET", "/api/orders/mine", "worker-201")
record("补充 维修员访问学生报修列表", "worker-201", "GET", "/api/orders/mine", "worker-201", None, 403, st, resp)
st, resp = call("GET", "/api/orders/available", None)
record("补充 未携带凭据访问接口", "（无凭据）", "GET", "/api/orders/available", None, None, 401, st, resp)

# ============================================================
# 三、并发抢单：两名维修员同一时刻抢同一张 OPEN 工单（重复 3 轮）
# ============================================================
concurrency_rounds = []
print("\n=== 并发抢单测试（3 轮） ===")
for round_no in range(1, 4):
    creator = "student-101" if round_no % 2 == 1 else "student-102"
    st, resp = call("POST", "/api/orders", creator, {"category": "OTHER", "room": f"2栋 30{round_no}", "description": f"并发测试单 {round_no}"})
    must(st == 201, "并发测试创建工单失败")
    oid = resp["id"]
    barrier = threading.Barrier(2)
    outcomes = []
    lock = threading.Lock()

    def worker_claim(key):
        barrier.wait()
        s, r = call("POST", f"/api/orders/{oid}/claim", key)
        with lock:
            outcomes.append({"key": key, "status": s, "response": r})

    t201 = threading.Thread(target=worker_claim, args=("worker-201",))
    t202 = threading.Thread(target=worker_claim, args=("worker-202",))
    t201.start(); t202.start(); t201.join(); t202.join()

    statuses = sorted(o["status"] for o in outcomes)
    must(statuses == [200, 409], f"并发轮次 {round_no} 应一人 200 一人 409，实际 {statuses}")
    winner = next(o for o in outcomes if o["status"] == 200)
    loser = next(o for o in outcomes if o["status"] == 409)
    winner_id = 201 if winner["key"] == "worker-201" else 202
    loser_id = 202 if winner_id == 201 else 201
    must(winner["response"]["status"] == "ASSIGNED" and winner["response"]["workerId"] == winner_id, "胜者响应应为 ASSIGNED 且负责人正确")

    # 验证数据库结果：工单负责人唯一、历史只有一条 CLAIM、败者任务列表无该单、待接池无该单
    st, hist = call("GET", f"/api/orders/{oid}/history", creator)
    must(len(hist) == 2 and hist[0]["action"] == "CREATE" and hist[1]["action"] == "CLAIM", "并发后历史应为 CREATE + 唯一一条 CLAIM")
    must(hist[1]["actorId"] == winner_id and hist[1]["note"] == f"维修员 {winner_id}", "CLAIM 事件操作人应为胜者")
    st, avail = call("GET", "/api/orders/available", f"worker-{winner_id}")
    must(all(o["id"] != oid for o in avail), "并发后待接池不应再有该工单")
    st, win_tasks = call("GET", "/api/orders/tasks", f"worker-{winner_id}")
    must(any(o["id"] == oid for o in win_tasks), "胜者任务列表应包含该工单")
    st, lose_tasks = call("GET", "/api/orders/tasks", f"worker-{loser_id}")
    must(all(o["id"] != oid for o in lose_tasks), "败者任务列表不应包含该工单")

    round_rec = {
        "round": round_no, "orderId": oid, "creator": creator,
        "results": [{"key": o["key"], "status": o["status"], "response": brief(o["response"])} for o in outcomes],
        "winnerKey": winner["key"], "winnerWorkerId": winner_id,
        "loserKey": loser["key"], "loserStatus": loser["status"], "loserMessage": loser["response"].get("message") if isinstance(loser["response"], dict) else None,
        "history": [{"id": h["id"], "action": h["action"], "actorId": h["actorId"], "status": h["status"], "note": h["note"]} for h in hist],
        "winnerTaskHasOrder": True, "loserTaskHasOrder": False, "availableHasOrder": False,
    }
    concurrency_rounds.append(round_rec)
    RESULTS.append({
        "case": f"并发轮次{round_no} 201与202同时抢单", "actor": "worker-201 & worker-202",
        "method": "POST", "path": f"/api/orders/{oid}/claim", "requestKey": "worker-201 / worker-202",
        "requestBody": None, "expectedStatus": "200 + 409", "actualStatus": statuses,
        "response": round_rec["results"], "ok": True, "notes": f"胜者 {winner['key']}，历史仅一条 CLAIM",
        "extra": round_rec,
    })
    print(f"[PASS] 轮次 {round_no}: 工单 id={oid}（{creator} 提交）statuses={statuses} 胜者={winner['key']} "
          f"败者={loser['key']}({loser['response'].get('message')}) 历史={[(h['action'], h['actorId']) for h in hist]}")

# ============================================================
# 四、最终数据库状态快照（通过只读接口汇总）
# ============================================================
st, all_101 = call("GET", "/api/orders/mine", "student-101")
st, all_102 = call("GET", "/api/orders/mine", "student-102")
final_snapshot = {
    "student101Orders": [{"id": o["id"], "status": o["status"], "workerId": o["workerId"], "room": o["room"], "description": o["description"]} for o in all_101],
    "student102Orders": [{"id": o["id"], "status": o["status"], "workerId": o["workerId"], "room": o["room"], "description": o["description"]} for o in all_102],
}
print("\n最终工单快照 student-101:", json.dumps(final_snapshot["student101Orders"], ensure_ascii=False))
print("最终工单快照 student-102:", json.dumps(final_snapshot["student102Orders"], ensure_ascii=False))

with open(os.path.join(OUT_DIR, "day02-test-raw.json"), "w", encoding="utf-8") as f:
    json.dump({"baseUrl": BASE, "results": RESULTS, "concurrencyRounds": concurrency_rounds, "finalSnapshot": final_snapshot}, f, ensure_ascii=False, indent=2)

passed = sum(1 for r in RESULTS if r["ok"])
print(f"\n全部测试完成：{passed}/{len(RESULTS)} 通过，原始记录已写入 docs/day02-test-raw.json")