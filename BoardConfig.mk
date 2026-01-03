#
# Copyright (C) 2025 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

DEVICE_PATH := device/xiaomi/klee
BUILD_BROKEN_DUP_RULES := true
IGNORE_PREFER32_ON_DEVICE := true

# Architecture
TARGET_ARCH := arm64
TARGET_ARCH_VARIANT := armv9-a
TARGET_CPU_ABI := arm64-v8a
TARGET_CPU_VARIANT := cortex-a76

# Virtual A/B
AB_OTA_PARTITIONS := \
    odm \
    odm_dlkm \
    product \
    system \
    system_dlkm \
    system_ext \
    vendor \
    vendor_dlkm

# Boot Image
AB_OTA_PARTITIONS += \
    boot

BOARD_BOOTIMAGE_PARTITION_SIZE := 67108864

# Bootconfig
BOARD_BOOTCONFIG += \

# Bootloader
TARGET_BOOTLOADER_BOARD_NAME := klee
TARGET_NO_BOOTLOADER := true

    odm \
    odm_dlkm \
    product \
    system \
    system_dlkm \
    system_ext \
    vendor \
    vendor_dlkm

