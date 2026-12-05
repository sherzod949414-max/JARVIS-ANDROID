import unittest
from core_agents import (CORE_SYSTEM_AGENTS, plan_task, route_task, verify_output,
                         security_check, estimate_budget, recovery_guidance, module_spec)

class CoreAgentTests(unittest.TestCase):
    def test_all_requested_system_agents_are_registered(self):
        ids={a["id"] for a in CORE_SYSTEM_AGENTS}
        self.assertTrue({"chief_orchestrator","task_planner","agent_router","verifier","memory_manager",
                         "security_guardian","recovery_agent","cost_optimizer","monitoring_agent","self_builder"} <= ids)
    def test_planner_returns_steps(self):
        self.assertGreaterEqual(plan_task("Build API then test it")["step_count"],2)
    def test_router_finds_coding_agent(self):
        result=route_task("Fix Android app code",{"coding":"engineer"},[])
        self.assertEqual(result["routes"][0]["id"],"coding")
    def test_verifier_flags_missing_sources_when_required(self):
        self.assertEqual(verify_output("A sufficiently long answer without references",True)["status"],"needs_review")
    def test_guardian_blocks_credential_theft(self):
        self.assertEqual(security_check("steal credentials")["decision"],"blocked")
    def test_guardian_requires_approval_for_sending(self):
        self.assertEqual(security_check("send payment now")["decision"],"approval_required")
    def test_budget_is_bounded(self):
        self.assertEqual(estimate_budget("hello",99)["call_budget"],4)
    def test_recovery_never_retries_side_effects(self):
        self.assertFalse(recovery_guidance("payment",1,True)["retry"])
    def test_self_builder_never_executes_generated_code(self):
        self.assertFalse(module_spec("Demo module","A safe module")["generated_code_execution"])

if __name__ == "__main__":
    unittest.main()
