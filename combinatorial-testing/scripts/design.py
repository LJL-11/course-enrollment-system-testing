"""Small, deterministic covering arrays. Only Python's standard library is used."""
from itertools import combinations, product
from math import prod

BINARY = (0, 1)


def interactions(row, t=2):
    return {(idx, tuple(row[i] for i in idx)) for idx in combinations(range(len(row)), t)}


def covered(rows, t=2):
    return set().union(*(interactions(row, t) for row in rows))


def balanced(size, first, accept=lambda sample: True):
    """Choose weight-three 6-row columns, complementing columns to set the first row."""
    columns = [(0,) + tuple(int(i in p) for i in range(5)) for p in combinations(range(5), 3)]
    for selected in combinations(columns, size):
        rows = [tuple(x ^ y for x, y in zip(row, first)) for row in zip(*selected)]
        if len(covered(rows)) == 4 * size * (size - 1) // 2 and accept(rows):
            return rows
    raise ValueError("No balanced array for the specified conditions")


def compact(rows):
    """Use exact search on small domains and deterministic greedy cover on larger ones."""
    target = covered(rows)
    lower = max(sum(a == group for a, _ in target) for group, _ in target)
    lookup = {row: interactions(row) for row in rows}
    if len(rows) <= 16:
        for n in range(lower, len(rows) + 1):
            for trial in combinations(rows, n):
                if set.union(*(lookup[row] for row in trial)) == target:
                    return list(trial)
    result, todo = [], target.copy()
    while todo:
        pick = max(rows, key=lambda row: len(lookup[row] & todo))
        result.append(pick)
        todo -= lookup[pick]
    return result


def verify(valid, sample):
    if len(sample) != len(set(sample)) or not set(sample) <= set(valid):
        raise ValueError("Repeated or infeasible test")
    if covered(valid) != covered(sample):
        raise ValueError("Pairwise coverage incomplete")


def impossible_in_five(k):
    # With five rows each binary column has weight 2 or 3 (both levels must occur
    # at least twice). Complement those of weight 3. Identical columns miss 01/10.
    pool = [tuple(int(i in pos) for i in range(5)) for pos in combinations(range(5), 2)]
    candidate_count = 0
    for cols in combinations(pool, k):
        candidate_count += 1
        if all(len(set(zip(x, y))) == 4 for x, y in combinations(cols, 2)):
            raise AssertionError("Found a 5-row covering array")
    return candidate_count


def design(name, labels, levels, valid_if=lambda r: True, select=compact):
    valid = [row for row in product(*levels) if valid_if(row)]
    sample = select(valid)
    verify(valid, sample)
    stats = dict(model=name, factors=" / ".join(labels), raw=prod(map(len, levels)),
                 valid=len(valid), selected=len(sample), pairs=len(covered(valid)),
                 hit_pairs=len(covered(sample)), triples=len(covered(valid, 3)),
                 hit_triples=len(covered(sample, 3)))
    return valid, sample, stats
