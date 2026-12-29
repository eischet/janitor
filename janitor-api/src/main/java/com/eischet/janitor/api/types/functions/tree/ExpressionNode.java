// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.Nullable;

/**
 * A node of the expression tree of an {@link JInspectableFunction}.
 * The tree describes the code only; values are produced by {@link JInspectableFunction#evaluate}.
 * Nodes are compared by identity when evaluated, so pass the very nodes of the function's tree.
 */
public sealed interface ExpressionNode permits ParameterNode, NameNode, ConstantNode, ListNode, MemberNode, MethodCallNode,
        FunctionCallNode, ComparisonNode, LogicNode, NotNode, ArithmeticNode, OpaqueNode {

    /**
     * @return where the node is in the script source
     */
    @Nullable Location getLocation();

    /**
     * @return true if this node or one of its children refers to a parameter of the function
     */
    default boolean usesParameters() {
        return switch (this) {
            case ParameterNode ignored -> true;
            case NameNode ignored -> false;
            case ConstantNode ignored -> false;
            case ListNode list -> list.getElements().stream().anyMatch(ExpressionNode::usesParameters);
            case MemberNode member -> member.getTarget().usesParameters();
            case MethodCallNode call -> call.getTarget().usesParameters() || call.getArguments().stream().anyMatch(a -> a.getValue().usesParameters());
            case FunctionCallNode call -> call.getArguments().stream().anyMatch(a -> a.getValue().usesParameters());
            case ComparisonNode comparison -> comparison.getLeft().usesParameters() || comparison.getRight().usesParameters();
            case LogicNode logic -> logic.getLeft().usesParameters() || logic.getRight().usesParameters();
            case NotNode not -> not.getOperand().usesParameters();
            case ArithmeticNode arithmetic -> arithmetic.getLeft().usesParameters() || arithmetic.getRight().usesParameters();
            case OpaqueNode opaque -> opaque.mayUseParameters();
        };
    }

}
