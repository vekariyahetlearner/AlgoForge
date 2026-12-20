#pragma once
class Node {
public:
    int val;
    Node* prev;
    Node* next;
    Node* child;
    Node(int v = 0) : val(v), prev(nullptr), next(nullptr), child(nullptr) {}
};
