import os
import csv
import pandas as pd
import numpy as np

results_dir = r"C:\Users\chint\SE_project\jmeter_results"

test_definitions = [
    ("Health Baseline", "GET /api/health", "health_baseline.jtl", 1, 1, 1),
    ("Health Light Load", "GET /api/health", "health_light.jtl", 5, 5, 2),
    ("Health Moderate Load", "GET /api/health", "health_moderate.jtl", 10, 10, 2),
    ("Churn Baseline", "GET /api/ml/churn/high-risk?limit=6", "churn_baseline.jtl", 1, 1, 1),
    ("Churn Light Load", "GET /api/ml/churn/high-risk?limit=6", "churn_light.jtl", 5, 5, 2),
    ("Churn Moderate Load", "GET /api/ml/churn/high-risk?limit=6", "churn_moderate.jtl", 10, 10, 2),
]

summary_rows = []

for scenario, endpoint, jtl_file, threads, rampup, loops in test_definitions:
    path = os.path.join(results_dir, jtl_file)
    df = pd.read_csv(path)

    sample_count = len(df)
    elapsed_series = df["elapsed"]
    avg_resp = round(elapsed_series.mean(), 2)
    median_resp = round(elapsed_series.median(), 2)
    p90_resp = round(elapsed_series.quantile(0.90), 2)
    min_resp = int(elapsed_series.min())
    max_resp = int(elapsed_series.max())

    # Duration = (max(timestamp + elapsed) - min(timestamp)) in seconds
    t_start = df["timeStamp"].min()
    t_end = (df["timeStamp"] + df["elapsed"]).max()
    dur_sec = (t_end - t_start) / 1000.0
    if dur_sec <= 0:
        dur_sec = elapsed_series.max() / 1000.0

    throughput = round(sample_count / dur_sec, 2) if dur_sec > 0 else sample_count

    total_bytes = df["bytes"].sum()
    total_sent = df["sentBytes"].sum()
    recv_kb_sec = round((total_bytes / 1024.0) / dur_sec, 2) if dur_sec > 0 else 0
    sent_kb_sec = round((total_sent / 1024.0) / dur_sec, 2) if dur_sec > 0 else 0

    error_count = (df["success"] == False).sum()
    error_pct = round((error_count / sample_count) * 100.0, 2)

    status_codes = "/".join(str(code) for code in df["responseCode"].unique())

    row = {
        "Test Scenario": scenario,
        "Endpoint": endpoint,
        "Threads": threads,
        "Ramp-up (s)": rampup,
        "Loops": loops,
        "Samples": sample_count,
        "Status Code": status_codes,
        "Average (ms)": avg_resp,
        "Median (ms)": median_resp,
        "90% Line (ms)": p90_resp,
        "Min (ms)": min_resp,
        "Max (ms)": max_resp,
        "Throughput (req/s)": throughput,
        "Error %": f"{error_pct}%",
        "Received (KB/s)": recv_kb_sec,
        "Sent (KB/s)": sent_kb_sec,
    }
    summary_rows.append(row)

out_csv = os.path.join(results_dir, "jmeter_performance_metrics.csv")
keys = summary_rows[0].keys()
with open(out_csv, "w", newline="", encoding="utf-8") as f:
    writer = csv.DictWriter(f, fieldnames=keys)
    writer.writeheader()
    writer.writerows(summary_rows)

print(f"Metrics CSV written to {out_csv}\n")
for r in summary_rows:
    print(r)
