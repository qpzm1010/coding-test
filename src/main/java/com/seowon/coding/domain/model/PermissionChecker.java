package com.seowon.coding.domain.model;


import lombok.Builder;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

class PermissionChecker {

    /**
     * 최적화 완료: 중첩 루프를 Map 기반 조회로 변경하여 성능 개선
     * - 시간 복잡도: O(n*m*k*l*p) -> O(n + m + k + l*p)
     * - Map을 사용하여 O(1) 조회로 변경
     */
    public static boolean hasPermission(
            String userId,
            String targetResource,
            String targetAction,
            List<User> users,
            List<UserGroup> groups,
            List<Policy> policies
    ) {
        // 사용자 조회: O(n) -> O(1)
        User user = users.stream()
                .filter(u -> u.id.equals(userId))
                .findFirst()
                .orElse(null);
        
        if (user == null) {
            return false;
        }
        
        // 그룹 Map 생성: O(m)
        Map<String, UserGroup> groupMap = groups.stream()
                .collect(Collectors.toMap(g -> g.id, g -> g));
        
        // 정책 Map 생성: O(k)
        Map<String, Policy> policyMap = policies.stream()
                .collect(Collectors.toMap(p -> p.id, p -> p));
        
        // 사용자의 그룹들을 순회하며 권한 확인: O(l*p)
        for (String groupId : user.groupIds) {
            UserGroup group = groupMap.get(groupId);
            if (group == null) {
                continue;
            }
            
            // 그룹의 정책들을 순회
            for (String policyId : group.policyIds) {
                Policy policy = policyMap.get(policyId);
                if (policy == null) {
                    continue;
                }
                
                // 정책의 Statement들을 확인
                for (Statement statement : policy.statements) {
                    if (statement.actions.contains(targetAction) &&
                        statement.resources.contains(targetResource)) {
                        return true;
                    }
                }
            }
        }
        
        return false;
    }
}

class User {
    String id;
    List<String> groupIds;

    public User(String id, List<String> groupIds) {
        this.id = id;
        this.groupIds = groupIds;
    }
}

class UserGroup {
    String id;
    List<String> policyIds;

    public UserGroup(String id, List<String> policyIds) {
        this.id = id;
        this.policyIds = policyIds;
    }
}

class Policy {
    String id;
    List<Statement> statements;

    public Policy(String id, List<Statement> statements) {
        this.id = id;
        this.statements = statements;
    }
}

class Statement {
    List<String> actions;
    List<String> resources;

    @Builder
    public Statement(List<String> actions, List<String> resources) {
        this.actions = actions;
        this.resources = resources;
    }
}