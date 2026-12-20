#pragma once
#include <vector>
class Employee {
public:
    int id;
    int importance;
    std::vector<int> subordinates;
};
