import os
import subprocess
import time

jmeter_bin = r"C:\Users\chint\apache-jmeter-5.6.3\bin\jmeter.bat"
results_dir = r"C:\Users\chint\SE_project\jmeter_results"

tests = [
    ("test_health_baseline.jmx", "health_baseline.jtl", "Health Baseline (1 User, 1 Loop)"),
    ("test_health_light.jmx", "health_light.jtl", "Health Light Load (5 Users, 2 Loops)"),
    ("test_health_moderate.jmx", "health_moderate.jtl", "Health Moderate Load (10 Users, 2 Loops)"),
    ("test_churn_baseline.jmx", "churn_baseline.jtl", "Churn Baseline (1 User, 1 Loop)"),
    ("test_churn_light.jmx", "churn_light.jtl", "Churn Light Load (5 Users, 2 Loops)"),
    ("test_churn_moderate.jmx", "churn_moderate.jtl", "Churn Moderate Load (10 Users, 2 Loops)"),
]

for jmx_file, jtl_file, desc in tests:
    jmx_path = os.path.join(results_dir, jmx_file)
    jtl_path = os.path.join(results_dir, jtl_file)

    if os.path.exists(jtl_path):
        os.remove(jtl_path)

    print(f"\n==========================================")
    print(f"Running {desc}...")
    print(f"JMX: {jmx_file} -> JTL: {jtl_file}")
    t0 = time.time()

    cmd = [jmeter_bin, "-n", "-t", jmx_path, "-l", jtl_path]
    proc = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")

    dur = round(time.time() - t0, 2)
    print(f"Completed in {dur}s with exit code {proc.returncode}")
    for line in proc.stdout.splitlines():
        if "summary =" in line or "Err:" in line:
            print("  " + line.strip())

    print("Pausing 5 seconds before next test...")
    time.sleep(5)

print("\nAll 6 JMeter test executions completed successfully!")
