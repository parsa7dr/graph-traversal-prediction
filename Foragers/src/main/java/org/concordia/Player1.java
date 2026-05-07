package org.concordia;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Player1 {

    public char texture = '1';
    public int x;
    public int y;
    public int score;

    private static final double DISTANCE_WEIGHT = 2.0;
    private static final double ENEMY_RACE_PENALTY = 12.0;
    private static final double ENEMY_TIE_PENALTY = 4.0;
    private static final double ENDGAME_DISTANCE_PENALTY = 1.5;

    private static class SearchResult {
        final Map<Tile, Tile> parent = new HashMap<>();
        final Map<Tile, Integer> distance = new HashMap<>();
    }

    public Player1(int x, int y) {
        this.x = x;
        this.y = y;
        this.score = 0;
    }

    private SearchResult breadthFirstSearch(Tile start) {
        SearchResult result = new SearchResult();
        ArrayDeque<Tile> queue = new ArrayDeque<>();

        queue.add(start);
        result.parent.put(start, null);
        result.distance.put(start, 0);

        while (!queue.isEmpty()) {
            Tile current = queue.removeFirst();

            for (Tile neighbour : current.neighbours) {
                if (neighbour == null || neighbour.collision || result.distance.containsKey(neighbour)) {
                    continue;
                }

                result.parent.put(neighbour, current);
                result.distance.put(neighbour, result.distance.get(current) + 1);
                queue.addLast(neighbour);
            }
        }

        return result;
    }

    private List<Tile> buildPath(Tile target, Map<Tile, Tile> parent) {
        List<Tile> path = new ArrayList<>();
        Tile current = target;

        while (current != null) {
            path.add(0, current);
            current = parent.get(current);
        }

        return path;
    }

    public List<Tile> findPath(GameState state) {
        Tile start = state.tiles[state.p1_y][state.p1_x];
        SearchResult mySearch = breadthFirstSearch(start);
        Tile enemyStart = state.tiles[state.p2_y][state.p2_x];
        SearchResult enemySearch = breadthFirstSearch(enemyStart);

        Tile bestTarget = null;
        double bestEvaluation = Double.NEGATIVE_INFINITY;

        for (Tile[] row : state.tiles) {
            for (Tile tile : row) {
                if (!tile.treasurePresent || tile.treasure == null) {
                    continue;
                }

                Integer myDistance = mySearch.distance.get(tile);
                if (myDistance == null || myDistance == 0) {
                    continue;
                }

                int enemyDistance = enemySearch.distance.getOrDefault(tile, Integer.MAX_VALUE / 4);
                int value = tile.treasure.value;

                double evaluation = value * 10.0;
                evaluation -= myDistance * DISTANCE_WEIGHT;

                if (enemyDistance < myDistance) {
                    evaluation -= ENEMY_RACE_PENALTY;
                } else if (enemyDistance == myDistance) {
                    evaluation -= ENEMY_TIE_PENALTY;
                } else {
                    evaluation += Math.min(6.0, enemyDistance - myDistance);
                }

                if (myDistance > state.rounds_left) {
                    evaluation -= 1000.0;
                } else {
                    evaluation -= myDistance * ENDGAME_DISTANCE_PENALTY / Math.max(1, state.rounds_left);
                }

                if (evaluation > bestEvaluation) {
                    bestEvaluation = evaluation;
                    bestTarget = tile;
                }
            }
        }

        if (bestTarget == null) {
            List<Tile> stayStill = new ArrayList<>();
            stayStill.add(start);
            return stayStill;
        }

        return buildPath(bestTarget, mySearch.parent);
    }

    public List<Tile> predictPath(GameState state) {
        Tile enemyStart = state.tiles[state.p2_y][state.p2_x];
        SearchResult enemySearch = breadthFirstSearch(enemyStart);

        Tile predictedTarget = null;
        double bestEvaluation = Double.NEGATIVE_INFINITY;

        for (Tile[] row : state.tiles) {
            for (Tile tile : row) {
                if (!tile.treasurePresent || tile.treasure == null) {
                    continue;
                }

                Integer distance = enemySearch.distance.get(tile);
                if (distance == null || distance == 0) {
                    continue;
                }

                double evaluation = tile.treasure.value * 10.0 - distance * 2.0;
                if (evaluation > bestEvaluation) {
                    bestEvaluation = evaluation;
                    predictedTarget = tile;
                }
            }
        }

        if (predictedTarget == null) {
            List<Tile> stayStill = new ArrayList<>();
            stayStill.add(enemyStart);
            return stayStill;
        }

        return buildPath(predictedTarget, enemySearch.parent);
    }

    public Tile moveDecision(GameState state) {
        updatePlayer(state);

        Tile current = state.tiles[this.y][this.x];
        List<Tile> myPath = findPath(state);

        if (myPath == null || myPath.size() < 2) {
            return current;
        }

        List<Tile> enemyPath = predictPath(state);
        Tile myNext = myPath.get(1);
        Tile myTarget = myPath.get(myPath.size() - 1);

        if (enemyPath != null && !enemyPath.isEmpty()) {
            Tile enemyTarget = enemyPath.get(enemyPath.size() - 1);

            if (myTarget == enemyTarget && enemyPath.size() <= myPath.size()) {
                SearchResult mySearch = breadthFirstSearch(current);
                Tile alternateTarget = null;
                double bestEvaluation = Double.NEGATIVE_INFINITY;

                for (Tile[] row : state.tiles) {
                    for (Tile tile : row) {
                        if (!tile.treasurePresent || tile.treasure == null || tile == myTarget) {
                            continue;
                        }

                        Integer myDistance = mySearch.distance.get(tile);
                        if (myDistance == null || myDistance == 0 || myDistance > state.rounds_left) {
                            continue;
                        }

                        double evaluation = tile.treasure.value * 10.0 - myDistance * 2.0;
                        if (evaluation > bestEvaluation) {
                            bestEvaluation = evaluation;
                            alternateTarget = tile;
                        }
                    }
                }

                if (alternateTarget != null) {
                    List<Tile> alternatePath = buildPath(alternateTarget, mySearch.parent);
                    if (alternatePath.size() > 1) {
                        return alternatePath.get(1);
                    }
                }
            }
        }

        return myNext;
    }

    public void updatePlayer(GameState state) {
        this.x = state.p1_x;
        this.y = state.p1_y;
        this.score = state.p1_score;
    }

    public int getTeleport() {
        return 0;
    }
}
