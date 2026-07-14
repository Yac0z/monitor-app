package com.example.myapplication.collector

interface MetricCollector<T> {
    fun collect(): T
}
