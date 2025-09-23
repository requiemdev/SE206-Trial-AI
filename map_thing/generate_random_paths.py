from collections import defaultdict
import heapq
import random

random.seed(4)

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
    # Dijkstra's Algorithm
    heap = [(0, start, [start])]
    seen = set()
    while heap:
        (cost, node, path) = heapq.heappop(heap)
        if node in seen:
            continue
        seen.add(node)
        if node == end:
            return (cost, path)
        for (adj, weight) in connections.get(node, []):
            if adj not in seen:
                heapq.heappush(heap, (cost + weight, adj, path + [adj]))

    return (float("inf"), None)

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
        random.shuffle(connections.get(node, []))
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

NUM_PATHS = 10
STARTING_POINTS = [11, 12, 13, 14, 16, 17, 18, 19]

out = open(PATHS_FILE, "w")
def print_to_file(*args, **kwargs):
    print(*args, file=out, **kwargs)

def generate_path(stops, pauses, v=False):
    path = [(stops[0], 0)]
    t = 0

    curr = stops[0]
    for end in stops[1:]:
        if random.random() < 0.5:
            _, section = find_shortest_path(curr, end)
        else:
            section = find_random_path(curr, end)

        if section is None:
            print(f"Warning: No path found from {curr} to {end}, stopping path early.")
            section = [curr, end]
        else:
            section = section[1:]

        for pid in section:
            prev = points[path[-1][0]]
            curr = points[pid]
            dist = ((prev[0] - curr[0]) ** 2 + (prev[1] - curr[1]) ** 2) ** 0.5
            t += dist / 50.0
            path.append((pid, t))

        if v:
            print(f"Reached {end} at time {t:.2f}")

        pause = pauses.pop(0) if pauses else random.random() * 5 + 5
        t += pause
        path.append((end, t))
        curr = end
    return path

def print_path(path):
    print_to_file(len(path))
    for (pid, timestamp) in path:
        print_to_file(f"{pid} {timestamp:.2f}", end=" ")
    print_to_file()

print_to_file(NUM_PATHS+1)

AXEL_7_STOPS = [
    11, # Start
    55, # Control Center
    50, # Just outside control center
    55, # Control Center
    54, # Warehouse
    4,  #Filter bay entrance
    20, # Above conveyer A
    36, # Above conveyor C
    29, # Under conveyor C
    1, # Filter bay
    2,
    3,
    7
]

pauses = [2, 3, 2, 1, 7, 5, 5, 5, 1, 1, 1, 20]

axel_7_path = generate_path(AXEL_7_STOPS, pauses, True)
print_path(axel_7_path)


for _ in range(NUM_PATHS):
    start = random.choice(STARTING_POINTS)
    SECTIONS = 10
    stops = [start]
    for _ in range(SECTIONS):
        next_point = choose_random_point()
        while next_point == stops[-1]:
            next_point = choose_random_point()
        stops.append(next_point)

    pauses = [random.random() * 5 + 5 for _ in range(SECTIONS)]
    path = generate_path(stops, pauses)
    print_path(path)