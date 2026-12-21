# Runs every minute in the standby region.
# Main region down -> make the standby database cluster the writer.

import os

import boto3
from botocore.config import Config
from botocore.exceptions import BotoCoreError, ClientError

ALARM_NAME = os.environ["ALARM_NAME"]
ALARM_REGION = os.environ["ALARM_REGION"]
GLOBAL_CLUSTER = os.environ["GLOBAL_CLUSTER"]
TARGET_CLUSTER = os.environ["TARGET_CLUSTER"]

# Short timeouts: a dead region must not hang the function
quick = Config(connect_timeout=5, read_timeout=10, retries={"max_attempts": 2})
cloudwatch = boto3.client("cloudwatch", region_name=ALARM_REGION, config=quick)
rds = boto3.client("rds")


def main_region_state():
    # OK / ALARM / INSUFFICIENT_DATA, or UNREACHABLE if CloudWatch there doesn't answer
    try:
        alarms = cloudwatch.describe_alarms(AlarmNames=[ALARM_NAME])["MetricAlarms"]
        return alarms[0]["StateValue"] if alarms else "UNREACHABLE"
    except (BotoCoreError, ClientError) as err:
        print(f"Can't read the alarm: {err}")
        return "UNREACHABLE"


def handler(event, context):
    state = main_region_state()
    if state not in ("ALARM", "UNREACHABLE"):
        print(f"Main region looks fine ({state}).")
        return {"action": "none", "main_region": state}

    cluster = rds.describe_global_clusters(GlobalClusterIdentifier=GLOBAL_CLUSTER)["GlobalClusters"][0]
    writer = next((m["DBClusterArn"] for m in cluster["GlobalClusterMembers"] if m["IsWriter"]), None)

    if writer == TARGET_CLUSTER:
        print("Writer is already in this region.")
        return {"action": "none", "main_region": state, "writer": "here"}

    if cluster.get("FailoverState") or cluster["Status"] != "available":
        print(f"A move is already running ({cluster['Status']}).")
        return {"action": "wait", "main_region": state}

    if state == "ALARM":
        # Main region answers, only the app is down: switchover, no data lost
        print("Main region app is down: switchover to this region.")
        rds.switchover_global_cluster(GlobalClusterIdentifier=GLOBAL_CLUSTER, TargetDbClusterIdentifier=TARGET_CLUSTER)
        return {"action": "switchover", "main_region": state}

    # Main region doesn't answer at all: failover, may lose the last second of writes
    print("Main region unreachable: failover to this region.")
    rds.failover_global_cluster(
        GlobalClusterIdentifier=GLOBAL_CLUSTER,
        TargetDbClusterIdentifier=TARGET_CLUSTER,
        AllowDataLoss=True,
    )
    return {"action": "failover", "main_region": state}
