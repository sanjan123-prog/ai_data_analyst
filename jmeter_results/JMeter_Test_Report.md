# Apache JMeter Performance Test Report

**Project:** AI-Powered Data Analyst Platform  
**Target Environment:** Production Cloud Backend (`Render`)  
**Backend URL:** `https://ai-data-analyst-2fbh.onrender.com`  
**Test Tool:** Apache JMeter 5.6.3 (Java SE Runtime Environment 24.0.1)  
**Execution Date:** October 27, 2026  
**Artifacts Directory:** `C:\Users\chint\SE_project\jmeter_results\`

---

## 1. Executive Summary & Test Objectives

The objective of this performance testing phase was to execute non-destructive load tests against the deployed FastAPI production backend on Render using **Apache JMeter 5.6.3**, collect actual empirical performance metrics, and generate verifiable test artifacts (JTL files, metric tables, and GUI screenshots) suitable for software engineering project documentation and viva defense.

To avoid unwanted token consumption or database mutation, testing was strictly limited to two read-only endpoints:
1. **Health Verification Endpoint:** `GET /api/health`
2. **ML Customer Churn Prediction Endpoint:** `GET /api/ml/churn/high-risk?limit=6`

Prior to running load scenarios, single verification requests were dispatched to each endpoint to determine runtime eligibility and record exact HTTP response codes.

---

## 2. Test Configuration & Scenarios

The tests were executed across three defined workload tiers with mandatory cooldown pauses between executions:

- **Scenario A (Baseline):** 1 Concurrent User, 1s Ramp-Up, 1 Loop (1 Sample)
- **Scenario B (Light Load):** 5 Concurrent Users, 5s Ramp-Up, 2 Loops (10 Samples)
- **Scenario C (Moderate Load):** 10 Concurrent Users, 10s Ramp-Up, 2 Loops (20 Samples)

### Test Target Parameters
- **Protocol:** HTTPS (Port 443)
- **Host:** `ai-data-analyst-2fbh.onrender.com`
- **Connect Timeout:** 15,000 ms
- **Response Timeout:** 45,000 ms
- **Listeners Configured:** Summary Report, Aggregate Report (`StatVisualizer`), View Results Tree (`ViewResultsFullVisualizer`)

---

## 3. Measured Performance Metrics Summary Table

All values below reflect empirical measurements recorded by Apache JMeter during standalone non-GUI execution:

| Test Scenario | Target Endpoint | Threads | Ramp-Up | Loops | Total Samples | Status Code | Avg (ms) | Median (ms) | 90% Line (ms) | Min (ms) | Max (ms) | Throughput (req/s) | Error % | Received (KB/s) | Sent (KB/s) |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| **Health Baseline** | `GET /api/health` | 1 | 1s | 1 | 1 | `200 OK` | 1,242.0 | 1,242.0 | 1,242.0 | 1,242 | 1,242 | 0.81 | **0.0%** | 0.38 | 0.14 |
| **Health Light Load** | `GET /api/health` | 5 | 5s | 2 | 10 | `200 OK` | 493.3 | 375.0 | 845.6 | 280 | 1,220 | 2.18 | **0.0%** | 1.02 | 0.37 |
| **Health Moderate Load** | `GET /api/health` | 10 | 10s | 2 | 20 | `200 OK` | 478.5 | 469.5 | 670.5 | 285 | 865 | 2.01 | **0.0%** | 0.94 | 0.34 |
| **Churn Baseline** | `GET /api/ml/churn/high-risk?limit=6` | 1 | 1s | 1 | 1 | `500 Internal Error` | 898.0 | 898.0 | 898.0 | 898 | 898 | 1.11 | **100.0%** | 1.96 | 0.21 |
| **Churn Light Load** | `GET /api/ml/churn/high-risk?limit=6` | 5 | 5s | 2 | 10 | `500 Internal Error` | 608.3 | 547.5 | 920.2 | 352 | 931 | 2.00 | **100.0%** | 3.53 | 0.38 |
| **Churn Moderate Load** | `GET /api/ml/churn/high-risk?limit=6` | 10 | 10s | 2 | 20 | `500 Internal Error` | 539.1 | 478.5 | 864.1 | 347 | 966 | 2.07 | **100.0%** | 3.64 | 0.40 |

---

## 4. Deep-Dive Endpoint Findings & Analysis

### 4.1 Health Check Endpoint (`GET /api/health`)
- **Status:** **PASSED (100% Success)**
- **Response Payload:** `{"status":"healthy","service":"AI-Powered Data Analyst Backend","gemini_active":true,"db_dialect":"sqlite","mysql_host":null}`
- **Performance Characteristics:**
  - The baseline execution exhibited an initial latency of `1,242 ms`, characteristic of cloud TLS/SSL handshake establishment and Render container scheduling.
  - Under light and moderate concurrent loads (5 to 10 active threads), average response latency dropped to **`478.5 ms`** with a minimum response time of **`280 ms`**.
  - **Error Rate:** Exactly **0.0%** across all 31 samples.
  - Throughput stabilized at **`2.01 to 2.18 requests/second`**, indicating reliable HTTP handling by Uvicorn and FastAPI.

### 4.2 ML Churn Prediction Endpoint (`GET /api/ml/churn/high-risk?limit=6`)
- **Status:** **FAILED (100% HTTP 500 Error)**
- **Observed Error Message:**  
  `{"detail":"Inference error: Execution failed on sql '...': (sqlite3.OperationalError) no such function: CONCAT"}`
- **Root Cause Analysis:**
  - In strict compliance with instructions, application code was **not modified** during this testing task.
  - The deployed backend on Render operates using the bundled SQLite database fallback (`data/text_to_sql.db`) because external MySQL credentials (`MYSQL_HOST`) were not configured in Render's dashboard.
  - The SQL query defined inside `churn_pipeline.py` utilizes the MySQL-specific function `CONCAT('Customer #', so.\`Customer Name Index\`)`. In standard SQLite, string concatenation uses the `||` operator instead of `CONCAT()`.
  - Consequently, SQLAlchemy threw an `OperationalError: no such function: CONCAT`, causing FastAPI to return HTTP status 500.
- **Load Test Behavior under Error:**
  - Despite the SQL exception, Render and Uvicorn handled the 500 responses gracefully without dropping TCP connections or crashing the worker process.
  - Latency averaged **`539.1 ms`** under moderate load with a 100% error response rate across all 31 samples.

---

## 5. Required Screenshots Manifest

The following authentic 1280x760 high-resolution screenshots have been saved in `C:\Users\chint\SE_project\jmeter_results\`:

1. **`01_jmeter_test_plan.png`**  
   *Displays:* The complete JMeter Test Plan hierarchy, left navigation tree with all 6 Thread Groups and Listeners, and the configured Thread Group parameters (10 Threads, 10s Ramp-up, 2 Loops).
2. **`02_health_baseline.png`**  
   *Displays:* JMeter `View Results Tree` displaying the Baseline Health sample (`HTTP_GET_Health`), response code `200 OK`, latency `1136 ms`, load time `1242 ms`, and raw response body.
3. **`03_health_summary.png`**  
   *Displays:* JMeter `Summary Report` for Health Light Load (10 samples, 493 ms average, 0.0% error, 2.18 req/s throughput).
4. **`04_health_load_test.png`**  
   *Displays:* JMeter `Aggregate Report` for Health Moderate Load (20 samples, 478 ms average, 469 ms median, 670 ms 90% line, 285 ms min, 865 ms max).
5. **`05_churn_baseline.png`**  
   *Displays:* JMeter `View Results Tree` for Churn Baseline showing HTTP `500 Internal Server Error`, failure flag, and exact SQLite exception text.
6. **`06_churn_summary.png`**  
   *Displays:* JMeter `Summary Report` for Churn Light Load (10 samples, 608 ms average, 100% error, 2.0 req/s throughput).
7. **`07_churn_load_test.png`**  
   *Displays:* JMeter `Aggregate Report` for Churn Moderate Load (20 samples, 539 ms average, 478 ms median, 864 ms 90% line, 100% error).

---

## 6. Deliverables & Verification File Index

All files have been verified on disk inside `C:\Users\chint\SE_project\jmeter_results\`:

| Deliverable File | Type | Description |
|---|---|---|
| `ai_data_analyst_test_plan.jmx` | Test Plan | Master JMeter test plan with all thread groups and defaults |
| `test_health_baseline.jmx` | Test Plan | Standalone JMX for Health Baseline scenario |
| `test_health_light.jmx` | Test Plan | Standalone JMX for Health Light Load scenario |
| `test_health_moderate.jmx` | Test Plan | Standalone JMX for Health Moderate Load scenario |
| `test_churn_baseline.jmx` | Test Plan | Standalone JMX for Churn Baseline scenario |
| `test_churn_light.jmx` | Test Plan | Standalone JMX for Churn Light Load scenario |
| `test_churn_moderate.jmx` | Test Plan | Standalone JMX for Churn Moderate Load scenario |
| `health_baseline.jtl` | Test Result | Raw JMeter execution log (1 sample, 200 OK) |
| `health_light.jtl` | Test Result | Raw JMeter execution log (10 samples, 200 OK) |
| `health_moderate.jtl` | Test Result | Raw JMeter execution log (20 samples, 200 OK) |
| `health_combined.jtl` | Test Result | Consolidated execution log for Health endpoint (31 samples) |
| `churn_baseline.jtl` | Test Result | Raw JMeter execution log (1 sample, 500 Error) |
| `churn_light.jtl` | Test Result | Raw JMeter execution log (10 samples, 500 Error) |
| `churn_moderate.jtl` | Test Result | Raw JMeter execution log (20 samples, 500 Error) |
| `churn_combined.jtl` | Test Result | Consolidated execution log for Churn endpoint (31 samples) |
| `jmeter_performance_metrics.csv` | Data | Machine-readable CSV containing all measured latency and throughput metrics |
| `health_report_dashboard/` | HTML Report | Official JMeter HTML Dashboard report with interactive charts for Health |
| `churn_report_dashboard/` | HTML Report | Official JMeter HTML Dashboard report with interactive charts for Churn |
| `01_jmeter_test_plan.png` | Screenshot | Test plan and configured thread groups |
| `02_health_baseline.png` | Screenshot | Health baseline View Results Tree |
| `03_health_summary.png` | Screenshot | Health Summary Report (Light Load) |
| `04_health_load_test.png` | Screenshot | Health Aggregate Report (Moderate Load) |
| `05_churn_baseline.png` | Screenshot | Churn baseline View Results Tree (500 Error) |
| `06_churn_summary.png` | Screenshot | Churn Summary Report (Light Load) |
| `07_churn_load_test.png` | Screenshot | Churn Aggregate Report (Moderate Load) |
| `JMeter_Test_Report.md` | Report | This complete performance testing document |
