from collections import defaultdict
import heapq
import random

POINTS_FILE = "src/main/resources/data/map_points.txt"
EDGES_FILE = "src/main/resources/data/map_edges.txt"

# Output
PATHS_FILE = "src/main/resources/data/map_paths.txt"

points = {}
with open(POINTS_FILE, "r") as points_file:
    for line in points_file:
        line = line.strip()
        if line:
            pid, x, y = line.split()
            points[int(pid)] = (float(x), float(y))

connections = defaultdict(list)
with open(EDGES_FILE, "r") as edges_file:
    for line in edges_file:
        line = line.strip()
        if line:
            pid1, pid2 = map(int, line.split())
            dist = ((points[pid1][0] - points[pid2][0]) ** 2 + (points[pid1][1] - points[pid2][1]) ** 2) ** 0.5
            connections[pid1].append((pid2, dist))
            connections[pid2].append((pid1, dist))

def find_shortest_path(start, end):
    # Shuffle connections to introduce randomness in path selection
    for conn in connections.values():
        random.shuffle(conn)
    queue = [(0, start, [])]
    seen = set()
    while queue:
        (cost, node, path) = heapq.heappop(queue)
        if node in seen:
            continue
        seen.add(node)
        path = path + [node]
        if node == end:
            return (cost, path)
        for (adj, weight) in connections.get(node, []):
            if adj not in seen:
                heapq.heappush(queue, (cost + weight, adj, path))

def find_random_path(start, end):
    # DFS Path
    stack = [(start, [start])]
    seen = set()
    while stack:
        (node, path) = stack.pop()
        if node in seen:
            continue
        seen.add(node)
        if node == end:
            return path
        for (adj, _) in connections.get(node, []):
            if adj not in seen:
                stack.append((adj, path + [adj]))

point_selection_weights = {} # Weighting for point selection, every point in a region splits the weight
REGION_SIZE = 75
points_by_region = defaultdict(list)
for pid, (x, y) in points.items():
    region_key = (int(x) // REGION_SIZE, int(y) // REGION_SIZE)
    points_by_region[region_key].append(pid)

for region_key, pids in points_by_region.items():
    weight = 1 / len(pids)
    for pid in pids:
        point_selection_weights[pid] = weight

total_weight = sum(point_selection_weights.values())
for pid in point_selection_weights:
    point_selection_weights[pid] /= total_weight

def choose_random_point():
    r = random.random()
    cumulative = 0
    for pid, weight in point_selection_weights.items():
        cumulative += weight
        if r < cumulative:
            return pid
    return pid  # Fallback

NUM_PATHS = 5
STARTING_POINTS = [11, 12, 13, 14, 16, 17, 18, 19]

out = open(PATHS_FILE, "w")
def print_to_file(*args, **kwargs):
    print(*args, file=out, **kwargs)

print_to_file(NUM_PATHS)

for _ in range(NUM_PATHS):
    start = random.choice(STARTING_POINTS)
    SECTIONS = 10
    path = [start]
    for _ in range(SECTIONS):
        end = choose_random_point()
        while end == path[-1]:
            end = choose_random_point()
        section = find_random_path(path[-1], end)
        if section is None:
            print(f"Warning: No path found from {path[-1]} to {end}, stopping path early.")
            section = [path[-1], end]
        else:
            section = section[1:]  # Avoid duplicating the start point
        path.extend(section)

    print_to_file(len(path))
    t = 0
    for i in range(len(path) - 1):
        p1 = points[path[i]]
        p2 = points[path[i + 1]]
        dist = ((p1[0] - p2[0]) ** 2 + (p1[1] - p2[1]) ** 2) ** 0.5
        t += dist / 25  # Assume average speed of 50 units per time
        print_to_file(f"{path[i]} {t:.2f}")