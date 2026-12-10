from langgraph.graph import END, START, StateGraph

from app.agents.nodes import chat_nodes as nodes
from app.agents.state import AgentState


def chat_graph():
    builder = StateGraph(AgentState)
    for name in ("intent_node", "validate_intent", "clarification", "guidance", "collect", "rank", "compose", "validate_response"):
        builder.add_node(name, getattr(nodes, name))
    builder.add_edge(START, "intent_node")
    builder.add_edge("intent_node", "validate_intent")
    builder.add_conditional_edges("validate_intent", nodes.route,
                                  {"clarification": "clarification", "guidance": "guidance", "collect": "collect"})
    builder.add_edge("clarification", "compose")
    builder.add_edge("guidance", "compose")
    builder.add_edge("collect", "rank")
    builder.add_edge("rank", "compose")
    builder.add_edge("compose", "validate_response")
    builder.add_edge("validate_response", END)
    return builder.compile()
