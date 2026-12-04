/* Native memory reader. Wired when NDK is enabled. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static long read_kb(const char *key) {
    FILE *f = fopen("/proc/meminfo", "r");
    if (!f) return -1;
    char line[128];
    long value = -1;
    size_t n = strlen(key);
    while (fgets(line, sizeof(line), f)) {
        if (strncmp(line, key, n) == 0) {
            value = strtol(line + n, NULL, 10);
            break;
        }
    }
    fclose(f);
    return value;
}

long aether_mem_available_kb(void) { return read_kb("MemAvailable:"); }
long aether_mem_total_kb(void) { return read_kb("MemTotal:"); }
