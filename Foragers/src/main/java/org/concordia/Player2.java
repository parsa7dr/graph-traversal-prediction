package org.concordia;

import java.util.*;

public class Player2 {

    public char texture = '2';
    public int x;
    public int y;
    public int score;

    private static final double VALUE_WEIGHT = 6.0;
    private static final double DISTANCE_WEIGHT = 2.5;
    private static final double ENEMY_PENALTY_WEIGHT = 1.0;
    private static final double WIN_RACE_BONUS = 2.0;
    private static final double ZONE_VALUE_WEIGHT = 1.2;
    private double computeAreaPotential(Tile center,
                                        GameState state,
                                        Map<Tile, Integer> myDistance,
                                        Map<Tile, Integer> enemyDistance) {
        double total = 0.0;

        for (int i = 0; i < state.tiles.length; i++) {
            for (int j = 0; j < state.tiles[0].length; j++) {
                Tile t = state.tiles[i][j];
                if (!t.treasurePresent) continue;

                int localDx = Math.abs(t.x - center.x);
                int localDy = Math.abs(t.y - center.y);
                int localRadius = Math.max(localDx, localDy);
                if (localRadius > 2) continue;

                double localWeight;
                if (localRadius <= 1) {
                    localWeight = 1.0;
                } else if (localRadius <= 2) {
                    localWeight = 0.8;
                } else if (localRadius <= 3) {
                    localWeight = 0.6;
                } else {
                    localWeight = 0.4;
                }

                int myDist = myDistance.getOrDefault(t, Integer.MAX_VALUE / 4);
                int enemyDist = enemyDistance.getOrDefault(t, Integer.MAX_VALUE / 4);

                if (myDist <= enemyDist + 1) {
                    total += t.treasure.value * localWeight;
                } else if (enemyDist + 1 < myDist) {
                    total += t.treasure.value * 0.15 * localWeight;
                }
            }
        }

        return total;
    }


    private double computeLocalSafeValue(Tile start,
                                         GameState state,
                                         Map<Tile, Integer> myDistance,
                                         Map<Tile, Integer> enemyDistance) {
        double total = 0.0;

        for (int i = 0; i < state.tiles.length; i++) {
            for (int j = 0; j < state.tiles[0].length; j++) {
                Tile t = state.tiles[i][j];
                if (!t.treasurePresent) continue;
                if (!myDistance.containsKey(t)) continue;

                int dist = myDistance.get(t);
                if (dist > 3) continue;

                int enemyDist = enemyDistance.getOrDefault(t, Integer.MAX_VALUE / 4);
                if (dist > enemyDist + 1) continue;

                double weight;
                if (dist <= 1) {
                    weight = 1.0;
                } else if (dist == 2) {
                    weight = 0.8;
                } else {
                    weight = 0.6;
                }

                total += t.treasure.value * weight;
            }
        }

        return total;
    }

    private double computeRichDollarRegionBonus(Tile center,
                                                GameState state,
                                                Map<Tile, Integer> myDistance,
                                                Map<Tile, Integer> enemyDistance) {
        double total = 0.0;
        int dollarCount = 0;

        for (int i = 0; i < state.tiles.length; i++) {
            for (int j = 0; j < state.tiles[0].length; j++) {
                Tile t = state.tiles[i][j];
                if (!t.treasurePresent) continue;
                if (t.treasure.value != 25) continue;

                int localDx = Math.abs(t.x - center.x);
                int localDy = Math.abs(t.y - center.y);
                int localRadius = Math.max(localDx, localDy);
                if (localRadius > 3) continue;

                int myDist = myDistance.getOrDefault(t, Integer.MAX_VALUE / 4);
                int enemyDist = enemyDistance.getOrDefault(t, Integer.MAX_VALUE / 4);
                if (myDist > enemyDist + 1) continue;

                double localWeight;
                if (localRadius <= 1) {
                    localWeight = 1.0;
                } else if (localRadius == 2) {
                    localWeight = 0.8;
                } else {
                    localWeight = 0.6;
                }

                total += 25.0 * localWeight;
                dollarCount++;
            }
        }

        if (dollarCount >= 2) {
            total += dollarCount * 30.0;
        }

        return total;
    }

    private double computeCentClusterBonus(Tile center,
                                           GameState state,
                                           Map<Tile, Integer> myDistance,
                                           Map<Tile, Integer> enemyDistance) {
        double total = 0.0;
        int centCount = 0;

        for (int i = 0; i < state.tiles.length; i++) {
            for (int j = 0; j < state.tiles[0].length; j++) {
                Tile t = state.tiles[i][j];
                if (!t.treasurePresent) continue;
                if (t.treasure.value != 10) continue;

                int localDx = Math.abs(t.x - center.x);
                int localDy = Math.abs(t.y - center.y);
                int localRadius = Math.max(localDx, localDy);
                if (localRadius > 3) continue;

                int myDist = myDistance.getOrDefault(t, Integer.MAX_VALUE / 4);
                int enemyDist = enemyDistance.getOrDefault(t, Integer.MAX_VALUE / 4);
                if (myDist > enemyDist + 1) continue;

                double localWeight;
                if (localRadius <= 1) {
                    localWeight = 1.0;
                } else if (localRadius == 2) {
                    localWeight = 0.75;
                } else {
                    localWeight = 0.5;
                }

                total += 10.0 * localWeight;
                centCount++;
            }
        }

        if (centCount >= 3) {
            total += centCount * 6.0;
        }

        return total;
    }



    private int targetX = -1;
    private int targetY = -1;
    private double lockedTargetScore = Double.NEGATIVE_INFINITY;
    private static final double RETARGET_THRESHOLD = 12.0;


    public Player2(int x, int y) {
        this.x = x;
        this.y = y;
        this.score = 0;
    }

    private Map<Tile, Integer> computeDistances(Tile start) {
        Queue<Tile> queue = new LinkedList<>();
        Map<Tile, Integer> distance = new HashMap<>();

        queue.add(start);
        distance.put(start, 0);

        while (!queue.isEmpty()) {
            Tile current = queue.poll();
            for (Tile neighbor : current.neighbours) {
                if (neighbor == null) continue;
                if (neighbor.collision) continue;
                if (!distance.containsKey(neighbor)) {
                    queue.add(neighbor);
                    distance.put(neighbor, distance.get(current) + 1);
                }
            }
        }

        return distance;
    }

    private Tile getClosestTreasure(Tile start, GameState state) {
        Map<Tile, Integer> distance = computeDistances(start);
        Tile bestTarget = null;
        int bestDistance = Integer.MAX_VALUE;
        int bestValue = -1;

        for (int i = 0; i < state.tiles.length; i++) {
            for (int j = 0; j < state.tiles[0].length; j++) {
                Tile t = state.tiles[i][j];
                if (!t.treasurePresent) continue;
                if (!distance.containsKey(t)) continue;

                int dist = distance.get(t);
                int value = t.treasure.value;
                if (dist < bestDistance || (dist == bestDistance && value > bestValue)) {
                    bestDistance = dist;
                    bestValue = value;
                    bestTarget = t;
                }
            }
        }

        return bestTarget;
    }

    private Tile getBestAdjacentTreasure(Tile start) {
        Tile best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        Queue<Tile> queue = new LinkedList<>();
        Map<Tile, Integer> dist = new HashMap<>();

        queue.add(start);
        dist.put(start, 0);

        while (!queue.isEmpty()) {
            Tile current = queue.poll();
            int d = dist.get(current);

            if (d > 4) continue;

            if (current != start && current.treasurePresent) {
                int value = current.treasure.value;

                int nearbyValue = 0;
                for (int i = 0; i < 4; i++) {
                    Tile neighbor = current.neighbours[i];
                    if (neighbor == null) continue;
                    if (neighbor.collision) continue;
                    if (!neighbor.treasurePresent) continue;
                    nearbyValue += neighbor.treasure.value;
                }

                double score = value * 2.0;
                score += nearbyValue * 1.2;
                score -= d * 6.0;

                // Prefer close cents/clusters over a farther isolated dollar.
                if (value == 10) {
                    score += 6.0;
                }
                if (value == 25 && d >= 3 && nearbyValue == 0) {
                    score -= 18.0;
                }
                if (d <= 2) {
                    score += 8.0;
                }

                if (score > bestScore) {
                    bestScore = score;
                    best = current;
                }
            }

            for (Tile neighbor : current.neighbours) {
                if (neighbor == null) continue;
                if (neighbor.collision) continue;
                if (!dist.containsKey(neighbor)) {
                    dist.put(neighbor, d + 1);
                    queue.add(neighbor);
                }
            }
        }

        return best;
    }


    private List<Tile> buildPathToTarget(Tile start, Tile target) {
        Queue<Tile> queue = new LinkedList<>();
        Map<Tile, Tile> parent = new HashMap<>();
        Set<Tile> visited = new HashSet<>();

        queue.add(start);
        visited.add(start);
        parent.put(start, null);

        while (!queue.isEmpty()) {
            Tile current = queue.poll();
            if (current == target) break;

            List<Tile> orderedNeighbors = new ArrayList<>();
            for (Tile neighbor : current.neighbours) {
                if (neighbor == null) continue;
                if (neighbor.collision) continue;
                if (visited.contains(neighbor)) continue;
                orderedNeighbors.add(neighbor);
            }

            orderedNeighbors.sort(Comparator
                    .comparingInt((Tile t) -> Math.abs(t.x - target.x) + Math.abs(t.y - target.y))
                    .thenComparingInt(t -> t.y)
                    .thenComparingInt(t -> t.x));

            for (Tile neighbor : orderedNeighbors) {
                visited.add(neighbor);
                parent.put(neighbor, current);
                queue.add(neighbor);
            }
        }

        List<Tile> path = new ArrayList<>();
        if (!visited.contains(target)) {
            path.add(start);
            return path;
        }

        Tile curr = target;
        while (curr != null) {
            path.add(curr);
            curr = parent.get(curr);
        }

        Collections.reverse(path);
        return path;
    }

    private Tile getBestTreasureNearPath(List<Tile> path, GameState state) {
        Tile bestTreasure = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < state.tiles.length; i++) {
            for (int j = 0; j < state.tiles[0].length; j++) {
                Tile candidate = state.tiles[i][j];
                if (!candidate.treasurePresent) continue;

                int minDeviation = Integer.MAX_VALUE;
                int earliestPathIndex = Integer.MAX_VALUE;

                for (int k = 0; k < path.size(); k++) {
                    Tile pathTile = path.get(k);
                    int deviation = Math.max(Math.abs(candidate.x - pathTile.x), Math.abs(candidate.y - pathTile.y));
                    if (deviation < minDeviation) {
                        minDeviation = deviation;
                        earliestPathIndex = k;
                    }
                }

                if (minDeviation > 3) continue;

                double score = candidate.treasure.value * 10.0;
                score -= earliestPathIndex * 0.7;
                score -= minDeviation * 3.0;

                //Strongly favours treasure that is directly on or immediately beside the route. ("en passant" method)
                if (minDeviation == 0) {
                    score += 10.0;
                } else if (minDeviation == 1) {
                    score += 6.0;
                }

                //favours treasure that appears early on the planned route.
                if (earliestPathIndex <= 2) {
                    score += 5.0;
                } else if (earliestPathIndex <= 4) {
                    score += 2.0;
                }

                //make nearby cents worth taking instead of blindly staying on the distant target. (maximizing points)
                if (candidate.treasure.value == 10 && minDeviation <= 1 && earliestPathIndex <= 4) {
                    score += 8.0;
                }

                if (score > bestScore) {
                    bestScore = score;
                    bestTreasure = candidate;
                }
            }
        }

        return bestTreasure;
    }

    public List<Tile> findPath(GameState state) {
        Tile start = state.tiles[this.y][this.x];
        Tile enemyStart = state.tiles[state.p1_y][state.p1_x];
        // Use predictPath to estimate opponent target
        List<Tile> predictedEnemyPath = predictPath(state);
        Tile predictedEnemyTarget = null;
        if (!predictedEnemyPath.isEmpty()) {
            predictedEnemyTarget = predictedEnemyPath.get(0);
        }

        Tile adjacentTreasure = getBestAdjacentTreasure(start);
        if (adjacentTreasure != null) {
            List<Tile> pathToNearby = buildPathToTarget(start, adjacentTreasure);
            //only lets the local pickup override win when it is truly nearby (1–2 moves).
            if (pathToNearby.size() >= 2 && pathToNearby.size() <= 3) {
                targetX = adjacentTreasure.x;
                targetY = adjacentTreasure.y;
                return pathToNearby;
            }
        }

        Tile lockedTarget = null;
        List<Tile> lockedPath = null;
        if (targetX != -1 && targetY != -1) {
            Tile candidateLockedTarget = state.tiles[targetY][targetX];
            if (candidateLockedTarget.treasurePresent) {
                List<Tile> candidateLockedPath = buildPathToTarget(start, candidateLockedTarget);
                if (candidateLockedPath.size() >= 2) {
                    int myLockedDist = candidateLockedPath.size() - 1;
                    int enemyLockedDist = computeDistances(enemyStart)
                            .getOrDefault(candidateLockedTarget, Integer.MAX_VALUE / 4);

                    //drops the target lock if the enemy is clearly winning a race.
                    if (myLockedDist >= enemyLockedDist + 2) {
                        targetX = -1;
                        targetY = -1;
                        lockedTargetScore = Double.NEGATIVE_INFINITY;
                    } else {
                        Tile pathTreasure = getBestTreasureNearPath(candidateLockedPath, state);
                        if (pathTreasure != null && pathTreasure != candidateLockedTarget) {
                            List<Tile> detourPath = buildPathToTarget(start, pathTreasure);
                            if (detourPath.size() >= 2) {
                                targetX = pathTreasure.x;
                                targetY = pathTreasure.y;
                                lockedTarget = pathTreasure;
                                lockedPath = detourPath;
                            }
                        }

                        if (lockedTarget == null) {
                            lockedTarget = candidateLockedTarget;
                            lockedPath = candidateLockedPath;
                        }
                    }
                }
            }
        }

        Queue<Tile> queue = new LinkedList<>();
        Map<Tile, Tile> parent = new HashMap<>();
        Map<Tile, Integer> myDistance = new HashMap<>();

        queue.add(start);
        parent.put(start, null);
        myDistance.put(start, 0);

        while (!queue.isEmpty()) {
            Tile current = queue.poll();
            for (Tile neighbor : current.neighbours) {
                if (neighbor == null) continue;
                if (neighbor.collision) continue;
                if (!myDistance.containsKey(neighbor)) {
                    queue.add(neighbor);
                    parent.put(neighbor, current);
                    myDistance.put(neighbor, myDistance.get(current) + 1);
                }
            }
        }

        Map<Tile, Integer> enemyDistance = computeDistances(enemyStart);
        double localSafeValue = computeLocalSafeValue(start, state, myDistance, enemyDistance);

        Tile bestTarget = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < state.tiles.length; i++) {
            for (int j = 0; j < state.tiles[0].length; j++) {
                Tile t = state.tiles[i][j];
                if (!t.treasurePresent) continue;
                if (!myDistance.containsKey(t)) continue;

                int dist = myDistance.get(t);
                if (dist == 0) continue;

                int value = t.treasure.value;
                int enemyDist = enemyDistance.getOrDefault(t, Integer.MAX_VALUE / 4);
                int raceMargin = Math.max(-2, Math.min(2, enemyDist - dist));

                List<Tile> candidatePath = buildPathToTarget(start, t);
                if (candidatePath.size() < 2) continue;

                double score = value * VALUE_WEIGHT - dist * DISTANCE_WEIGHT;
                double areaPotential = computeAreaPotential(t, state, myDistance, enemyDistance);
                double richDollarRegionBonus = computeRichDollarRegionBonus(t, state, myDistance, enemyDistance);
                double centClusterBonus = computeCentClusterBonus(t, state, myDistance, enemyDistance);
                score += areaPotential * ZONE_VALUE_WEIGHT;
                score += raceMargin * ENEMY_PENALTY_WEIGHT;
                score += richDollarRegionBonus * 0.55;
                score += centClusterBonus * 0.28;
                // Slight bonus for contesting predicted enemy target
                if (predictedEnemyTarget != null && t == predictedEnemyTarget) {
                    score += 5.0;
                }

                //stays committed to the current region unless a clearly better option appears.
                if (targetX != -1 && targetY != -1) {
                    int regionDistance = Math.max(Math.abs(t.x - targetX), Math.abs(t.y - targetY));
                    if (regionDistance <= 3) {
                        score += 12.0;
                    }
                }

                if (dist < enemyDist) {
                    score += WIN_RACE_BONUS;
                }
                if (dist <= 2) {
                    score += 8.0;
                }
                if (enemyDist + 2 < dist) {
                    score -= 10.0;
                }
                if (richDollarRegionBonus >= 40.0 && dist <= 8) {
                    score += 12.0;
                }
                if (centClusterBonus >= 18.0 && dist <= 6) {
                    score += 6.0;
                }

                if (lockedTarget != null && t == lockedTarget) {
                    lockedTargetScore = score;
                }

                if (score > bestScore) {
                    bestScore = score;
                    bestTarget = t;
                }
            }
        }

        if (lockedTarget != null && lockedPath != null && bestTarget != null && bestTarget != lockedTarget) {
            if (bestScore <= lockedTargetScore + RETARGET_THRESHOLD) {
                bestTarget = lockedTarget;
            }
        }


        if (bestTarget != null) {
            targetX = bestTarget.x;
            targetY = bestTarget.y;
            if (bestTarget != lockedTarget) {
                lockedTargetScore = bestScore;
            }
        } else {
            targetX = -1;
            targetY = -1;
            lockedTargetScore = Double.NEGATIVE_INFINITY;
        }

        if (bestTarget == lockedTarget && lockedPath != null && lockedPath.size() >= 2) {
            return lockedPath;
        }

        if (bestTarget == null) {
            List<Tile> path = new ArrayList<>();
            path.add(start);
            return path;
        }

        return buildPathToTarget(start, bestTarget);
    }

    public List<Tile> predictPath(GameState state) {
        Tile enemyStart = state.tiles[state.p1_y][state.p1_x];
        Tile predictedTarget = getClosestTreasure(enemyStart, state);

        List<Tile> prediction = new ArrayList<>();
        if (predictedTarget != null) {
            prediction.add(predictedTarget);
        }

        return prediction;
    }

    public Tile moveDecision(GameState state) {
        List<Tile> path = findPath(state);

        if (path == null || path.size() < 2) { //if no movement possible, stays in place (check)
            return state.tiles[this.y][this.x];
        }

        return path.get(1); //returns next step in path
    }

    public void updatePlayer(GameState state) {
        this.x     = state.p2_x;
        this.y     = state.p2_y;
        this.score = state.p2_score;
    }

    public int getTeleport() {
    return 0;
    }
}
