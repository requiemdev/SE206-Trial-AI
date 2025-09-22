from collections import defaultdict

POINTS_FILE = "src/main/resources/data/map_points.txt"
EDGES_FILE = "src/main/resources/data/map_edges.txt"

points = []

with open(POINTS_FILE, "r") as points_file:
    for line in points_file:
        line = line.strip()
        if line:
            pid, x, y = line.split()
            points.append((int(pid), float(x), float(y)))

if len(set(pid for pid, _, _ in points)) != len(points):
    raise ValueError("Duplicate point IDs found in points file.")

points_by_x = defaultdict(list)
points_by_y = defaultdict(list)

for pid, x, y in points:
    points_by_x[x].append((pid, y))
    points_by_y[y].append((pid, x))

edges = set()

for x, pts in points_by_x.items():
    pts.sort(key=lambda p: p[1])
    for i in range(len(pts) - 1):
        edges.add((pts[i][0], pts[i + 1][0]))

for y, pts in points_by_y.items():
    pts.sort(key=lambda p: p[1])
    for i in range(len(pts) - 1):
        edges.add((pts[i][0], pts[i + 1][0]))

edges = list(edges)
edges.sort()

with open(EDGES_FILE, "w") as edges_file:
    for pid1, pid2 in edges:
        edges_file.write(f"{pid1} {pid2}\n")