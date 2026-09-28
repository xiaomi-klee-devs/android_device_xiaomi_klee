Copyright (C) 2026 The LineageOS Project

Device configuration for POCO X8 Pro / Redmi Turbo 5
=========================================

The POCO X8 Pro / Redmi Turbo 5 (codenamed _"klee"_) are upper mid-range smartphones from Xiaomi's sub-brand POCO / REDMI.

Both devices were announced in April 2026.

## Device specifications

Basic   | Spec Sheet
-------:|:-------------------------
CPU     | Octa-core (1x3.4 GHz Cortex-A725 & 3x3.2 GHz Cortex-A725 & 4x2.2 GHz Cortex-A725)
Chipset | Mediatek Dimensity 8500-Ultra (MT6899)
GPU     | Mali-G720 MC8
Memory  | 8/12 GB RAM
Shipped Android Version | 16
Storage | 256/512 GB (UFS 4.1)
Battery | Non-removable Si/C Li-Ion 6500 mAh
Display | 1268 x 2756 pixels, 6.59 inches (~460 ppi pixel density)
Camera  | 50MP wide camera, 8MP ultra wide-angle camera, 20MP front camera

## Device picture

![POCO X8 Pro](https://i.postimg.cc/XYzND55T/c64f433dc38af4c11d04da2b02d78884.webp "POCO X8 Pro in Mint Green, Pure White & Classic Black")

## Patches required before using this tree

These patches below is needed to make IMS and bluetooth audio works fine:
- [Ims Patch 1](https://github.com/ShinkaiProject/shinkai_build_soong/commit/181e59e3806296d6ee09f1f558ac8427213c5a33)
- [Bluetooth Patch 1](https://github.com/ShinkaiProject/shinkai_packages_modules_Bluetooth/commit/e3f81c67fcba53405e1fdd37cc7406bb02282f2e)
- [Bluetooth Patch 2](https://github.com/ShinkaiProject/shinkai_packages_modules_Bluetooth/commit/eb96fa11c0b2595f07f83b09721a9326b6fa21bb)
